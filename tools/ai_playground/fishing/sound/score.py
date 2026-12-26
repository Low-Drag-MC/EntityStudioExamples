"""What the band plays. One tune in three keepings: `music`, a lullaby in three-four that never quite comes home, `music_storm`, the same
in minor and in six-eight, and `music_dawn`, in which it comes home. All in D; everything here was written for this game.

Notes are (beat from the beginning, length in beats, midi, velocity). In the text of a part a bar is a row of 'beat note length' with commas
between; an accent is '!' and a soft note '-'. A beat is a quarter of the lullaby and an eighth of the storm.
"""
import numpy as np

import sound as s

# the lullaby: 80 beats a minute, 60 bars, 135 seconds; at dawn 32 bars, 72 seconds
BEAT, BARS, DAWN_BARS = 33075, 60, 32
N, DAWN_N = BEAT * 3 * BARS, BEAT * 3 * DAWN_BARS
# the storm: two beats a second of three eighths each, 80 bars of a second
EIGHTH, STORM_BARS = 7350, 80
STORM_N = EIGHTH * 6 * STORM_BARS
# the lullaby breathes with every four bars: it hurries by this share in the middle of them and lingers at their ends
BREATH = 0.030


def seconds(beat):
    """When a beat of the lullaby comes."""
    return (beat + BREATH * 12 / s.TAU * np.sin(s.TAU * beat / 12)) * BEAT / s.SR


def quick(beat):
    """When an eighth of the storm comes: straight."""
    return beat * EIGHTH / s.SR


def bar(text, number, loud, up, size):
    """One bar of text as notes; bar 1 is the first."""
    out = []
    for word in filter(None, (w.strip() for w in text.split(','))):
        beat, name, length = word.split()
        much = loud
        while name[-1] in '!-':
            much = min(1.0, much * 1.2) if name[-1] == '!' else much * 0.75
            name = name[:-1]
        out.append(((number - 1) * size + float(beat), float(length), s.note(name) + up, much))
    return out


def tune(bars, first, loud=0.7, up=0, size=3):
    return [q for k, text in enumerate(bars) for q in bar(text, first + k, loud, up, size)]


# ---- the tune

A = ['0 F#4 1.95, 2 E4- 0.95', '0 A4 1.95, 2 D4- 0.95', '0 E4 1.95, 2 F#4- 0.95', '0 B3 2.6',
     '0 D4 1.95, 2 E4- 0.95', '0 G4 1.95, 2 F#4- 0.95', '0 E4 1.95, 2 C#4- 0.95', '0 D4 2.7']
A2 = ['0 F#4 1.95, 2 E4- 0.95', '0 A4 1.95, 2 D4- 0.95', '0 E4 1.95, 2 F#4- 0.95', '0 B4! 1.45, 1.5 C#5- 0.45, 2 A4 0.95',
      '0 G4 1.95, 2 F#4- 0.95', '0 E4 1.95, 2 D4- 0.95', '0 C#4 0.95, 1 D4- 0.95, 2 E4- 0.95', '0 D4 2.7']
B = ['0 A4 1.95, 2 B4 0.95', '0 D5 1.95, 2 C#5- 0.95', '0 B4 1.95, 2 G#4- 0.95', '0 A4 2.6',
     '0 F#4 1.95, 2 A4 0.95', '0 B4! 1.95, 2 E4- 0.95', '0 G4 0.95, 1 F#4- 0.95, 2 E4- 0.95', '0 E4 2.6']
LAST = A2[4:]

# ---- its chords: the lowest note and three above it, as a guitar takes them

CHORDS = {
    'Dmaj9': 'D3 A3 C#4 E4', 'D': 'D3 A3 D4 F#4', 'D/F#': 'F#2 D3 A3 D4', 'Bm7': 'B2 F#3 A3 D4', 'Gmaj7': 'G2 D3 F#3 B3', 'G': 'G2 D3 B3 D4', 'Em7': 'E2 B2 G3 D4',
    'A7': 'A2 E3 G3 C#4', 'A7sus': 'A2 E3 G3 D4', 'Gm6': 'G2 D3 Bb3 E4', 'E/D': 'D3 G#3 B3 E4', 'A/C#': 'C#3 A3 C#4 E4', 'F#m7': 'F#2 C#3 A3 E4', 'G/B': 'B2 G3 D4 B4'}
IN = 'D Bm7 Gmaj7 A7sus'.split()
FAR = 'Dmaj9 Bm7 Gmaj7 Em7 D/F# G A7 Bm7'.split()
NEAR = 'D Bm7 Gmaj7 Em7 G Gm6 A7sus D/F#'.split()
HOME = 'D Bm7 Gmaj7 Em7 G Gm6 A7sus D'.split()
MIDDLE = 'D Bm7 E/D A/C# F#m7 G/B Em7 A7sus'.split()


def chord(name):
    return [s.note(q) for q in CHORDS[name].split()]


def waves(names, first, loud=0.55, kind='wave'):
    """The guitar: six eighths that rise and fall like small waves, or half as many."""
    rows = {'wave': ((0, 0, 1.0), (0.5, 1, 0.66), (1, 2, 0.74), (1.5, 3, 0.84), (2, 2, 0.66), (2.5, 1, 0.58)),
            'slow': ((0, 0, 1.0), (1, 2, 0.72), (1.5, 3, 0.80), (2, 1, 0.62)),
            'drops': ((0, 0, 0.9), (1, 3, 0.75))}[kind]
    out = []
    for k, name in enumerate(names):
        notes = chord(name)
        for beat, i, much in rows:
            # a bar is never the same twice: now and then one of its eighths is left out
            if kind == 'wave' and (k * 5 + i) % 7 == 3 and beat in (0.5, 2.5):
                continue
            # the fourth gives way in the end
            m = s.note('C#4') if (kind, name, beat) == ('wave', 'A7sus', 2.5) else notes[i]
            long = 0.55 if (kind, name, i) == ('wave', 'A7sus', 3) else 3.02 - beat
            out.append(((first - 1 + k) * 3 + beat, long, m, loud * much))
    return out


def rises(names, first, loud=0.5, up=0):
    """The harp: each chord run up over two octaves and left to ring."""
    out = []
    for k, name in enumerate(names):
        low, a, b, c = chord(name)
        run = (a, b, c, a + 12, b + 12, c + 12)
        for j, m in enumerate(run):
            out.append(((first - 1 + k) * 3 + 0.5 * j, 3.02 - 0.5 * j, m + up, loud * (0.8, 0.62, 0.68, 0.78, 0.7, 0.6)[j]))
    return out


# ---- music

def sings():
    """The concertina: the tune, a second voice under its repeat, and low long notes while the harp has it."""
    return (tune(A, 5, 0.62) + tune(A2, 13, 0.70) + tune(B, 25, 0.76) + tune(LAST, 53, 0.54))


def under():
    second = ['0 A3 2.7', '0 F#3 2.7', '0 B3 2.7', '0 G4 1.45, 1.5 G4- 0.45, 2 F#4- 0.95', '0 B3 1.95, 2 D4- 0.95', '0 Bb3 2.8', '0 A3 2.8', '0 F#3 2.6, 0 A3 2.6']
    middle = ['0 F#4 1.95, 2 D4 0.95', '0 F#4 2.8', '0 G#4 1.95, 2 E4 0.95', '0 E4 2.6', '0 C#4 2.8', '0 D4 2.8', '0 B3 2.8', '0 D4 2.6']
    inner = ['0 F#3 2.8, 0 A3 2.8', '0 F#3 2.8, 0 D4 2.8', '0 B3 2.8, 0 D4 2.8', '0 G3 2.8, 0 B3 2.8', '0 B3 2.8, 0 D4 2.8', '0 Bb3 2.8, 0 D4 2.8', '0 A3 2.8, 0 D4 1.9, 2 C#4 0.9', '0 A3 2.7, 0 D4 2.7']
    return tune(second, 13, 0.42) + tune(middle, 25, 0.44) + tune(inner, 33, 0.40)


def guitar():
    return (waves(IN, 1, 0.58) + waves(FAR, 5, 0.52) + waves(NEAR, 13, 0.56) + waves(MIDDLE, 25, 0.50, 'slow') + waves(NEAR, 33, 0.50) +
            waves('G Gm6 A7sus Bm7'.split(), 53, 0.40, 'drops'))


def harp():
    """Under the middle part, then with the tune an octave up, then single drops."""
    drops = ['0 D3 3, 1 A5- 2', '', '0 G3 3, 1.5 D5- 2', '', '0 F#3 3, 1 A5- 2', '', '0 A3 3, 1.5 E5- 2', '0 B3 3, 1 F#4 2, 2 D5- 3']
    ends = ['', '', '', '1 F#4- 2, 1.5 A4- 2, 2 D5- 3']
    return rises(MIDDLE, 25, 0.50) + tune(A2, 33, 0.74, 12) + tune(['2 A4- 1', '1 F#5- 1.5', '', '2.5 E5- 1', '1.5 B4- 1', '1.5 Bb4- 1', '', '1 A4- 2, 1.5 D5- 2, 2 F#5- 3'], 33, 0.44) + \
        tune(drops, 45, 0.50) + tune(ends, 53, 0.46)


def glass():
    """The glass harmonica: long tones above the repeat and the middle part, then the tune, from very far."""
    above = ['', '', '0 F#5 5.6', '', '0 D5 2.9', '0 Bb5- 2.8', '0 A5- 2.8', '0 F#5- 2.9']
    middle = ['0 A5- 5.6', '', '0 B5- 2.8', '0 A5- 2.8', '0 A5- 2.8', '0 F#5- 2.8', '0 E5- 5.6', '']
    return tune(above, 13, 0.50) + tune(middle, 25, 0.55) + tune([q.replace('-', '') for q in A], 45, 0.62, 12)


def bass():
    """Plucked: a note on the first beat, sometimes one more."""
    first = ['0 G2 2.6', '0 E2 1.8, 2 B1- 0.9', '0 F#2 2.6', '0 G2 2.6', '0 A1 1.8, 2 A2- 0.9', '0 B1 2.6']
    rows = ['0 D2 1.9, 2 A1- 0.9', '0 B1 2.6', '0 G1 1.9, 2 D2- 0.9', '0 E2 2.6', '0 G1 1.9, 2 B1- 0.9', '0 G1 2.6', '0 A1 1.9, 2 A2- 0.9', '0 F#1 1.4, 1.5 D2- 1.3']
    return tune(first, 7, 0.55) + tune(rows, 13, 0.62) + tune(rows, 33, 0.58)


def bowed():
    """The double bass with the bow: the middle part, and one long note under the glasses."""
    return tune(['0 D2 2.9', '0 B1 2.9', '0 D2 2.9', '0 C#2 2.9', '0 F#1 2.9', '0 B1 2.9', '0 E2 2.9', '0 A1 2.7'], 25, 0.55) + \
        tune(['0 D2 11.8', '', '', '', '0 D2 5.9', '', '0 A1 2.9', '0 B1 2.7'], 45, 0.42)


# ---- music_dawn

def dawn_sings():
    return tune(A, 1, 0.62) + tune(A2, 9, 0.70) + tune(LOWER, 17, 0.56) + tune(A2[:7] + ['0 D4 2.7'], 25, 0.74)


# what the concertina holds while the violins have the middle part
LOWER = ['0 F#4 1.95, 2 D4 0.95', '0 F#4 2.8', '0 G#4 1.95, 2 E4 0.95', '0 E4 2.6', '0 C#4 2.8', '0 D4 2.8', '0 B3 2.8', '0 D4 2.6']
DAWN_FIRST = 'D Bm7 Gmaj7 Em7 D/F# G A7 D'.split()


def dawn_under():
    second = ['0 A3 2.7', '0 F#3 2.7', '0 B3 2.7', '0 G4 1.45, 1.5 G4- 0.45, 2 F#4- 0.95', '0 B3 1.95, 2 D4- 0.95', '0 Bb3 2.8', '0 A3 2.8', '0 F#3 2.6, 0 A3 2.6']
    return tune(second, 9, 0.40) + tune(second, 25, 0.46)


def dawn_guitar():
    return waves(DAWN_FIRST, 1, 0.55) + waves(HOME, 9, 0.52) + waves(MIDDLE, 17, 0.50, 'slow') + waves(HOME, 25, 0.55)


def dawn_harp():
    return tune(['0 D4 3, 0.5 A4- 3, 1 D5 3, 1.5 F#5- 3', '', '', '0 E4 3, 0.5 B4- 3, 1 D5- 3, 1.5 G5- 1.5', '', '', '', '1 A4- 3, 1.5 D5- 3, 2 F#5- 3'], 1, 0.5) + \
        rises(HOME, 9, 0.40) + rises(MIDDLE, 17, 0.52) + tune(A2, 25, 0.60, 12) + rises(HOME, 25, 0.38)


def dawn_glass():
    return tune(['0 A5- 5.6', '', '0 F#5- 2.8', '0 G5- 2.8', '0 A5- 2.8', '0 B5- 2.8', '0 A5- 2.8', '0 F#5- 2.8'], 1, 0.5) + tune(A2, 25, 0.60, 12)


def dawn_bells():
    """The glockenspiel: a few drops of light, and the last time the head of the tune."""
    return tune(['', '', '', '2 G5- 1', '', '', '', '1 A5- 1, 2 D6- 1'], 1, 0.42) + tune(['', '2 A5- 1', '', '2 D6- 1', '', '', '2 E6- 1', '1 A5- 1, 2 D6- 1'], 9, 0.46) + \
        tune(['', '', '', '1 E6- 1, 2 A5- 1', '', '', '', '1 D6- 1, 2 C#6- 1'], 17, 0.46) + tune([A2[0], A2[1], A2[2], '0 B4 1.4, 1.5 C#5- 0.4, 2 A4 0.9', '', '', '', '1 F#5- 1, 2 A5- 1'], 25, 0.42, 12)


def dawn_bass():
    rows = ['0 D2 1.9, 2 A1- 0.9', '0 B1 2.6', '0 G1 1.9, 2 D2- 0.9', '0 E2 2.6', '0 G1 1.9, 2 B1- 0.9', '0 G1 2.6', '0 A1 1.9, 2 A2- 0.9', '0 D2 2.6']
    first = rows[:4] + ['0 F#1 2.6', '0 G1 2.6', '0 A1 1.9, 2 C#2- 0.9', '0 D2 1.9, 2 A1- 0.9']
    middle = ['0 D2 2.6', '0 B1 2.6', '0 D2 2.6', '0 C#2 2.6', '0 F#1 2.6', '0 B1 2.6', '0 E2 1.9, 2 G1- 0.9', '0 A1 1.9, 2 A1- 0.9']
    return tune(first, 1, 0.56) + tune(rows, 9, 0.62) + tune(middle, 17, 0.60) + tune(rows[:7] + ['0 D2 1.8, 2 A1- 0.9'], 25, 0.66)


def dawn_strings():
    """(violins, violas, cellos): a carpet from bar 5 on, the middle part to the violins, and the repeat of the tune above all."""
    violins = tune(['0 A4 2.95', '0 B4 2.95', '0 G4 2.95', '0 F#4 2.95'], 5, 0.40) + tune(['0 D5 5.9', '', '0 D5 2.95', '0 D5 2.95', '0 D5 2.95', '0 Bb4 2.95', '0 A4 1.95, 2 G4 0.95', '0 F#4 2.95'], 9, 0.42) + \
        tune(B, 17, 0.66) + tune(A2[:7] + ['0 D5 2.9'], 25, 0.60, 12)[:-1] + tune(['0 D5 2.9'], 32, 0.56)
    violas = tune(['0 D4 2.95', '0 D4 2.95', '0 C#4 2.95', '0 D4 2.95'], 5, 0.40) + tune(['0 A3 2.95', '0 F#4 2.95', '0 B3 2.95', '0 E4 2.95', '0 B3 2.95', '0 D4 2.95', '0 E4 2.95', '0 A3 2.95'], 9, 0.42) + \
        tune(['0 F#4 2.95', '0 F#4 2.95', '0 E4 2.95', '0 E4 2.95', '0 C#4 2.95', '0 D4 2.95', '0 B3 2.95', '0 D4 2.95'], 17, 0.45) + \
        tune(['0 A3 2.95', '0 F#4 2.95', '0 B3 2.95', '0 E4 2.95', '0 D4 2.95', '0 D4 2.95', '0 E4 2.95', '0 A3 2.95'], 25, 0.50)
    cellos = tune(['0 F#3 2.95', '0 G3 2.95', '0 E3 2.95', '0 D3 2.95'], 5, 0.42) + tune(['0 F#3 2.95', '0 B2 2.95', '0 D3 2.95', '0 E3 2.95', '0 D3 2.95', '0 E3 2.95', '0 E3 2.95', '0 D3 2.95'], 9, 0.44) + \
        tune(['0 D3 2.95', '0 B2 2.95', '0 D3 2.95', '0 C#3 2.95', '0 F#3 2.95', '0 B2 2.95', '0 E3 2.95', '0 A2 2.95'], 17, 0.48) + \
        tune(['0 F#3 2.95', '0 B2 2.95', '0 D3 2.95', '0 E3 2.95', '0 B3 2.95', '0 Bb3 2.95', '0 A3 1.95, 2 G3 0.95', '0 F#3 2.95'], 25, 0.52)
    return violins, violas, cellos


def dawn_horn():
    """The Old One's voice, kindly now: it answers from far."""
    return tune(['0 D3 5.9', '', '', '', '', '', '', ''], 1, 0.34) + tune(['', '', '', '0 G3 2.9', '0 D4 2.9', '0 D4 2.9', '0 E3 2.9', '0 F#3 2.9'], 9, 0.46) + \
        tune(['', '1 F#3 1.9', '', '1 E3 1.7', '', '1 G3 1.9', '', '0 A3 2.8'], 17, 0.46) + tune(['0 D4 2.9', '0 D4 2.9', '0 D4 2.9', '0 B3 2.9', '0 G3 2.9', '0 G3 2.9', '0 A3 2.9', '0 A3 2.7'], 25, 0.50)


# ---- music_storm: a beat is an eighth, a bar six of them

STORM_CHORDS = {'Dm': 'D3 A3 D4 F4', 'Bb': 'Bb2 F3 Bb3 D4', 'C': 'C3 G3 C4 E4', 'Gm': 'G2 D3 G3 Bb3', 'A7': 'A2 E3 A3 C#4', 'E0': 'E3 Bb3 D4 G4', 'F': 'F3 C4 F4 A4', 'A7sus': 'A2 E3 A3 D4'}
ST_IN = 'Dm Dm Bb A7 Dm Dm Gm A7'.split()
ST_A = 'Dm Bb C Gm Bb Gm A7 Dm'.split()
ST_A2 = 'Dm Bb C Gm Gm E0 A7 Dm'.split()
ST_B = 'Dm Bb Gm F Dm Gm E0 A7'.split()
STORM = ST_IN + ST_A + ST_A2 + ST_B + ST_A + ['Dm'] * 12 + 'Dm Dm Bb Bb Gm Gm A7 A7'.split() + ST_A + ST_A2 + 'A7 Bb A7sus A7'.split()

STORM_A = ['0 F4! 1.7, 2 F4- 0.7, 3 E4 1.7, 5 G4- 0.7', '0 A4! 1.7, 2 A4- 0.7, 3 D4 1.7, 5 D4- 0.7', '0 E4! 1.7, 2 E4- 0.7, 3 F4 1.7, 5 D4- 0.7', '0 Bb3! 2.6, 3 Bb3- 1.6, 5 C4- 0.7',
           '0 D4! 1.7, 2 D4- 0.7, 3 E4 1.7, 5 F4- 0.7', '0 G4! 1.7, 2 G4- 0.7, 3 F4 1.7, 5 D4- 0.7', '0 E4! 1.7, 2 E4- 0.7, 3 C#4 1.7, 5 A3- 0.7', '0 D4! 2.6, 3 D4- 0.7, 4 E4- 0.7']
STORM_A2 = STORM_A[:3] + ['0 Bb4! 1.7, 2 Bb4- 0.7, 3 A4 1.7, 5 F4- 0.7', '0 G4! 1.7, 2 G4- 0.7, 3 F4 1.7, 5 G4- 0.7', '0 E4! 1.7, 2 E4- 0.7, 3 D4 1.7, 5 E4- 0.7',
                         '0 C#4! 0.8, 1 D4- 0.8, 2 E4- 0.8, 3 G4 0.8, 4 F4- 0.8, 5 E4- 0.8', '0 D4! 2.8, 3 D4 1.2']
STORM_B = ['0 A3 2.9, 3 Bb3 2.9', '0 D4! 2.9, 3 C4 2.9', '0 Bb3 2.9, 3 G3 2.9', '0 A3 5.4', '0 F3 2.9, 3 A3 2.9', '0 Bb3! 2.9, 3 E3 2.9', '0 G3 1.9, 2 F3 1.9, 4 E3 1.9', '0 E3 5.2']
RUNS = ['0 D5 0.7, 1 E5- 0.7, 2 F5 0.7, 3 E5 0.7, 4 D5- 0.7, 5 A4- 0.7', '0 D5 0.7, 1 F5- 0.7, 2 D5 0.7, 3 Bb4 0.7, 4 D5- 0.7, 5 F4- 0.7', '0 G4 0.7, 1 C5- 0.7, 2 E5 0.7, 3 D5 0.7, 4 C5- 0.7, 5 G4- 0.7',
        '0 Bb4 1.6, 3 G4 0.7, 4 A4- 0.7, 5 Bb4- 0.7', '0 D5 0.7, 1 C5- 0.7, 2 Bb4 0.7, 3 F4 0.7, 4 Bb4- 0.7, 5 D5- 0.7', '0 Bb4 0.7, 1 A4- 0.7, 2 G4 0.7, 3 D5 0.7, 4 C5- 0.7, 5 Bb4- 0.7',
        '0 A4 0.7, 1 C#5- 0.7, 2 E5 0.7, 3 G5 0.7, 4 E5- 0.7, 5 C#5- 0.7', '0 D5! 1.6']


def storm_sings():
    """The concertina, out of breath: the tune in short notes, gasps in the calm, all of it again at the end."""
    gasps = ['', '', '0 A4 0.8, 1 A4- 0.6', '', '', '0 A4 0.8, 1 Bb4- 0.8, 2 A4- 0.6', '', '', '0 G4 0.8, 1 F4- 0.8, 2 E4- 0.6', '', '3 E4 0.8, 4 F4- 0.8, 5 E4- 0.6', '']
    climb = ['', '', '', '3 D4- 0.7, 4 E4- 0.7, 5 F4 0.7', '0 G4! 1.7, 3 D4- 0.7, 4 F4- 0.7, 5 G4 0.7', '0 Bb4! 1.7, 3 G4- 0.7, 4 A4- 0.7, 5 Bb4 0.7', '0 A4! 0.7, 1 C#5- 0.7, 2 E5 0.7, 3 A4! 0.7, 4 C#5- 0.7, 5 E5 0.7',
             '0 G5! 1.6, 2 F5- 0.7, 3 E5 0.7, 4 C#5 0.7, 5 A4 0.7']
    turn = ['0 C#5! 0.7, 1 A4- 0.7, 2 E4- 0.7, 3 C#5 0.7, 4 A4- 0.7, 5 E4- 0.7', '0 D5! 0.7, 1 Bb4- 0.7, 2 F4- 0.7, 3 D5 0.7, 4 Bb4- 0.7, 5 F4- 0.7', '0 E5! 0.7, 1 D5- 0.7, 2 A4- 0.7, 3 E5 0.7, 4 D5- 0.7, 5 A4- 0.7',
            '0 E5! 1.6, 3 C#5- 0.7']
    return tune(STORM_A, 9, 0.70, 0, 6) + tune(STORM_A2, 17, 0.76, 0, 6) + tune(RUNS, 33, 0.62, 0, 6) + tune(gasps, 41, 0.50, 0, 6) + tune(climb, 53, 0.66, 0, 6) + \
        tune(STORM_A, 61, 0.80, 0, 6) + tune(STORM_A2, 69, 0.84, 0, 6) + tune(turn, 77, 0.72, 0, 6)


def chord_bars(first, last):
    for number in range(first, last + 1):
        yield number, [s.note(q) for q in STORM_CHORDS[STORM[number - 1]].split()]


def gallop():
    """Violas and cellos in eighths: root, fifth, octave, and round again. (cellos, violas)"""
    cellos, violas = [], []
    for number, (r, f, o, t) in chord_bars(1, 80):
        b = (number - 1) * 6
        if 41 <= number <= 52:
            continue
        build = 0.5 + 0.35 * (number - 53) / 8 if 53 <= number <= 60 else 0.62 if number <= 8 else 0.56 if 25 <= number <= 32 else 0.72 if number >= 61 else 0.60
        for j, m in enumerate((r, f, o, r, o, f)):
            cellos.append((b + j, 0.8, m, build * (1.15, 0.66, 0.78, 1.0, 0.66, 0.78)[j]))
        if number >= 5:
            for j, m in enumerate((t, o, o, t, o, t)):
                violas.append((b + j, 0.8, m, build * (1.0, 0.6, 0.7, 0.92, 0.6, 0.75)[j]))
    return cellos, violas


def storm_bass():
    """The double bass: one and four, and a push over the bar."""
    out = []
    for number, (r, f, o, t) in chord_bars(1, 80):
        b = (number - 1) * 6
        low = r if r < s.note('E3') - 5 else r - 12
        if 41 <= number <= 52:
            continue
        loud = 0.6 + 0.3 * (number - 53) / 8 if 53 <= number <= 60 else 0.74 if number >= 61 else 0.66
        out += [(b, 1.8, low, loud), (b + 3, 1.6, low, loud * 0.86)] + ([(b + 5, 0.8, low + (f - r if f - r < 8 else 0) - 12 * (low + f - r > s.note('A2')), loud * 0.7)] if number % 2 == 0 else [])
    return out


def storm_low():
    """The tune in the low strings, bars 33 to 40."""
    return tune(STORM_A, 33, 0.84, -12, 6)


def storm_horn():
    """The horn: a call out of the opening, the middle part, calls in the calm, long notes under the last tune."""
    calls = ['', '0 A2 8', '', '', '', '0 D3 5, 5 F3- 0.9', '0 E3 8', '', '', '0 Bb2 5, 5 D3- 0.9', '0 A2 10', '']
    return tune(['0 D3 2.9, 3 A3 2.9', '0 G3 3.9, 4 E3 1.8'], 7, 0.66, 0, 6) + tune(STORM_B, 25, 0.88, 0, 6) + tune(calls, 41, 0.60, 0, 6) + tune(['0 Bb3 11', '', '0 C#4 8, 9 A3 2.8'], 57, 0.62, 0, 6) + \
        tune(['0 D3 5.8', '0 F3 5.8', '0 G3 5.8', '0 D3 5.8', '0 F3 5.8', '0 D3 5.8', '0 E3 5.8', '0 A3 2.8, 3 F3 2.8', '0 D3 5.8', '0 F3 5.8', '0 G3 5.8', '0 G3 2.9, 3 Bb3 2.9', '0 D4 5.8', '0 Bb3 5.8', '0 A3 5.8', '0 D3 5.6'], 61, 0.72, 0, 6) + \
        tune(['0 E3 5.8', '0 F3 5.8', '0 D3 5.8', '0 C#3 5.4'], 77, 0.70, 0, 6)


def storm_high():
    """The violins: shaking behind the middle part, rising before the last tune, and then the tune itself an octave up. (held, shaking)"""
    held = tune(STORM_A2[:3] + [STORM_A[3].replace('Bb3', 'Bb4').replace('C4', 'C5')] + STORM_A[4:], 61, 0.62, 12, 6)
    held = [q if not (63 * 6 <= q[0] < 64 * 6) else (q[0], q[1], q[2] - 12, q[3]) for q in held] + tune(STORM_A2, 69, 0.70, 12, 6)
    shaking = [((number - 1) * 6, 5.9, m + 12, 0.50) for number, notes in chord_bars(25, 32) for m in notes[2:]]
    for k, name in enumerate(('A4', 'A4', 'Bb4', 'D5', 'D5', 'E5', 'E5', 'G5')):
        shaking.append(((52 + k) * 6, 5.9, s.note(name), (0.24 + 0.07 * k, 0.31 + 0.07 * k)))
    shaking += [((number - 1) * 6, 5.9, notes[3] + 12, (0.55, 0.62)) for number, notes in chord_bars(77, 80)]
    return held, shaking


def storm_creeps():
    """In the calm: cellos shaking on a line that creeps down."""
    line = ['D3', 'D3', 'C#3', 'C#3', 'C3', 'C3', 'B2', 'B2', 'Bb2', 'Bb2', 'A2', 'A2']
    return [((40 + k) * 6, 5.95, s.note(q), 0.52) for k, q in enumerate(line)] + [((40 + k) * 6, 5.95, s.note('A3') if k < 8 else s.note('G3'), 0.36) for k in range(12)]


def storm_beats():
    """The frame drum: (beat, 'low' or 'edge', velocity)."""
    out = []
    for k in range(STORM_BARS):
        b, number = k * 6, k + 1
        if 41 <= number <= 52:
            # a heart
            out += [(b, 'low', 0.46), (b + 1, 'low', 0.26)] + ([(b + 4, 'edge', 0.16)] if number % 2 == 0 else [])
            continue
        big = 0.62 + 0.03 * (number - 53) if 53 <= number <= 60 else 0.60 if number <= 8 else 0.86 if number >= 61 else 0.74
        out += [(b, 'low', big), (b + 2, 'edge', big * 0.50), (b + 3, 'low', big * 0.78), (b + 5, 'edge', big * 0.58)]
        if number > 8:
            out += [(b + 1, 'edge', big * 0.28), (b + 4, 'edge', big * 0.34)]
        if number % 8 == 0 and number > 8:
            out = [q for q in out if q[0] < b + 3]
            out += [(b + 3 + j / 2, 'low' if j in (0, 3) else 'edge', big * (0.6 + 0.07 * j)) for j in range(6)]
    return out


# ---- dawn: three bars of the lullaby, and the window is open

def opens():
    """{who: notes in seconds} of the chord at dawn: its last bar is where `music_dawn` may begin."""
    b = BEAT / s.SR
    turn = lambda rows: [(beat * b, length * b, s.note(name), loud) for beat, name, length, loud in rows]
    return {
        'glasses': turn([(0, 'A5', 6.2, 0.55), (1.5, 'D5', 4.6, 0.42), (3, 'B5', 3.2, 0.50), (6, 'D6', 4.6, 0.50), (6, 'F#5', 4.8, 0.50), (6.5, 'A5', 4.2, 0.45)]),
        'cellos': turn([(0, 'G2', 3.0, 0.38), (0, 'D3', 3.0, 0.34), (3, 'A2', 3.0, 0.50), (3, 'E3', 3.0, 0.46), (6, 'D3', 5.0, 0.62), (6, 'A3', 5.0, 0.55)]),
        'violas': turn([(1, 'B3', 2.0, 0.34), (3, 'D4', 3.0, 0.46), (6, 'F#4', 5.0, 0.55), (6, 'D4', 5.0, 0.50)]),
        'violins': turn([(3, 'E4', 1.6, 0.36), (4.5, 'G4', 1.55, 0.46), (6, 'A4', 5.0, 0.55), (6, 'E5', 5.0, 0.42)]),
        'bow': turn([(3, 'A1', 3.0, 0.42), (6, 'D2', 5.0, 0.60)]),
        'horn': turn([(4, 'A3', 2.0, 0.42), (6, 'F#3', 4.8, 0.52)]),
        'concertina': turn([(6, 'D4', 4.6, 0.42), (6, 'A4', 4.6, 0.44)]),
        'harp': turn([(3 + 0.25 * k, name, 5.0, 0.34 + 0.02 * k) for k, name in enumerate('A2 E3 A3 B3 D4 E4 G4 A4 B4 D5 E5 G5'.split())] +
                     [(6 + 0.12 * k, name, 6.0, 0.62 - 0.02 * k) for k, name in enumerate('D3 A3 D4 F#4 A4 D5 F#5 A5'.split())])}


# ---- for check.py: all that is written

def written(name):
    """(samples, beats of a loop, when a beat comes, every note of a piece)."""
    if name == 'music':
        return N, BARS * 3, seconds, sings() + under() + guitar() + harp() + glass() + bass() + bowed()
    if name == 'music_dawn':
        return DAWN_N, DAWN_BARS * 3, seconds, dawn_sings() + dawn_under() + dawn_guitar() + dawn_harp() + dawn_glass() + dawn_bells() + dawn_bass() + sum(dawn_strings(), []) + dawn_horn()
    held, shaking = storm_high()
    return STORM_N, STORM_BARS * 6, quick, sum(gallop(), []) + storm_bass() + storm_low() + storm_sings() + storm_horn() + held + shaking + storm_creeps()
