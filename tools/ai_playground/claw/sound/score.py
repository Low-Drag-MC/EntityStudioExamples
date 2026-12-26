"""What the band plays: `music`, a slow song for late in the evening, and `music_big_loop`, its theme again, quicker, for the fight for the Big
One. Both in E flat; everything here was written for this game.

Notes are (beat from the beginning, length in beats, midi, velocity). In the text of a part a bar is a row of 'beat note length' with commas
between; an accent is '!' and a soft note '-'.
"""
import sound as s

# music: 96 beats a minute, 40 bars; a beat is a whole number of half samples and a bar one of samples
BEAT, BARS = 27562.5, 40
N = int(BEAT * 4 * BARS)
# the second sixteenth of each pair comes a little late: 54 to 46
SWING = 0.020
# music_big_loop: 120 beats a minute exactly, 32 bars
BIG_BEAT, BIG_BARS = 22050, 32
BIG_N = BIG_BEAT * 4 * BIG_BARS


def seconds(beat):
    """When a beat of `music` comes."""
    late = SWING if round(beat * 4) % 2 == 1 and abs(beat * 4 - round(beat * 4)) < 0.01 else 0.0
    return (beat + late) * BEAT / s.SR


def quick(beat):
    """When a beat of `music_big_loop` comes: straight."""
    return beat * BIG_BEAT / s.SR


def bar(text, number, loud=0.7, up=0):
    """One bar of text as notes; bar 1 is the first."""
    out = []
    for word in filter(None, (w.strip() for w in text.split(','))):
        beat, name, length = word.split()
        much = loud
        while name[-1] in '!-':
            much = min(1.0, much * 1.22) if name[-1] == '!' else much * 0.72
            name = name[:-1]
        out.append(((number - 1) * 4 + float(beat), float(length), s.note(name) + up, much))
    return out


def tune(bars, first, loud=0.7, up=0):
    return [q for k, text in enumerate(bars) for q in bar(text, first + k, loud, up)]


# ---- the chords: how the piano takes them, and the root of each

CHORDS = {
    'Abmaj9': ('Ab', 'G3 C4 Eb4 Bb4'), 'G7#5': ('G', 'F3 B3 Eb4 Bb4'), 'Cm9': ('C', 'Eb3 G3 Bb3 D4'), 'Cm9+': ('C', 'G3 Bb3 D4 Eb4'), 'Bbm9': ('Bb', 'Ab3 C4 Db4 F4'),
    'Eb13': ('Eb', 'G3 C4 Db4 F4'), 'Gm7': ('G', 'F3 Bb3 D4 G4'), 'C7b9': ('C', 'E3 Bb3 Db4 G4'), 'Fm9': ('F', 'Ab3 C4 Eb4 G4'), 'Bb13sus': ('Bb', 'Ab3 C4 Eb4 G4'),
    'Bb13': ('Bb', 'Ab3 C4 D4 G4'), 'Ebmaj9': ('Eb', 'G3 Bb3 D4 F4'), 'Ebmaj9+': ('Eb', 'G3 D4 F4 Bb4'), 'Dbmaj9': ('Db', 'F3 C4 Eb4 Ab4'), 'Cbmaj9': ('B', 'Eb3 Bb3 Db4 Gb4'),
    'F13': ('F', 'Eb3 A3 D4 G4'), 'Db13': ('Db', 'F3 Cb4 Eb4 Bb4')}


def chord(name):
    return [s.note(q) for q in CHORDS[name][1].split()]


def tones(name):
    """The notes of a chord as numbers from 0 to 11, its root among them."""
    return {m % 12 for m in chord(name)} | {s.note(CHORDS[name][0] + '4') % 12}


def rows(text):
    """[(beat, length, chord)] of a song written as 'chord chord/chord ...': a stroke halves a bar."""
    out = []
    for k, cell in enumerate(text.split()):
        names = cell.split('/')
        for j, name in enumerate(names):
            out.append((k * 4 + j * 4 // len(names), 4 // len(names), name))
    return out


A = 'Abmaj9 G7#5 Cm9+ Bbm9/Eb13 Abmaj9 Gm7/C7b9 Fm9 Bb13sus '
A2 = 'Abmaj9 G7#5 Cm9+ Bbm9/Eb13 Abmaj9 Gm7/C7b9 Fm9/Bb13 Ebmaj9+ '
B = 'Cm9 F13 Bbm9 Eb13 Abmaj9 Db13 Gm7/C7b9 Fm9/Bb13sus '
C = 'Ebmaj9+ Dbmaj9 Ebmaj9+ Dbmaj9 Cbmaj9 Bbm9 Abmaj9 Bb13sus '
SONG = rows(A + A2 + B + C + A)
BIG_A = 'Abmaj9 G7#5 Cm9+ Bbm9/Eb13 Abmaj9 Gm7/C7b9 Fm9 Bb13sus '
BIG_B = 'Fm9 Gm7 Abmaj9 Bb13 Cm9+ F13 Abmaj9 Bb13sus '
BIG = rows(BIG_A + BIG_A + BIG_B + BIG_A)


def chord_at(song, beat):
    return next(name for first, long, name in song if first <= beat < first + long)


# ---- the theme

HOOK = [
    '0.5 Bb4 0.4, 1 C5 0.4, 1.5 Eb5 0.6, 2.25 G5! 1.1, 3.5 F5 0.4',
    '0 Eb5 1.2, 1.5 F5- 0.4, 2 Eb5 0.4, 2.5 B4 1.2',
    '0 D5! 0.7, 0.75 C5 0.6, 1.5 G4 1.6',
    '1 Ab4- 0.4, 1.5 Bb4 0.4, 2 C5 0.7, 2.75 Db5 0.6, 3.5 C5- 0.4',
    '0 Bb4 0.4, 0.5 C5 0.4, 1 Eb5 0.4, 1.5 G5 0.6, 2.25 Bb5! 1.1, 3.5 Ab5 0.4',
    '0 G5 0.9, 1 F5- 0.4, 1.5 D5 0.4, 2 Db5 0.4, 2.5 E5 0.4, 3 G5 0.8',
    '0 Ab5! 0.7, 0.75 G5 0.6, 1.5 C5 1.8']
THEME = HOOK + ['1 Eb5- 0.4, 1.5 F5 0.4, 2 G5 0.4, 2.5 F5 1.2']
# the second time it comes home
HOME = HOOK[:3] + ['0.5 Ab4- 0.4, 1 Bb4 0.4, 1.5 C5 0.4, 2 Db5 0.7, 2.75 C5 0.6, 3.5 G4- 0.4'] + HOOK[4:6] + [
    '0 Ab5 0.7, 0.75 G5 0.6, 1.5 F5 0.4, 2 D5 0.4, 2.5 C5 0.4, 3 D5 0.8',
    '0 Eb5! 1.4, 2 Bb4- 0.4, 2.5 D5- 0.4, 3 F5- 0.9']
# the last time the piano has it, and it opens towards the beginning
AGAIN = HOOK + ['1 Eb5- 0.4, 1.5 F5- 0.4, 2.5 C5- 1.2']
# the vibraphone stands above it and answers where it breathes
ANSWER_A = ['0 C6 1.6', '1 B5- 1.6', '2.5 Eb5- 0.4, 3 G5 0.4, 3.5 Bb5 0.4', '0 C6 0.8', '0 Eb6 1.6', '', '2 G5- 0.4, 2.5 Ab5 0.4, 3 C6 0.9', '3 G5- 0.4, 3.5 Bb5- 0.4']
# B: the soft lead sings, two bars and two bars
SONG_B = [
    '0 G5 0.9, 1 Eb5 0.4, 1.5 D5 0.8, 2.5 Eb5 0.4, 3 G5 0.7',
    '0 A5! 1.6, 1.75 G5 0.6, 2.5 D5 1.2',
    '0 F5 0.9, 1 Db5 0.4, 1.5 C5 0.8, 2.5 Db5 0.4, 3 F5 0.7',
    '0 G5! 1.6, 1.75 F5 0.6, 2.5 C5 1.2',
    '0 Eb5 0.7, 0.75 G5 0.7, 1.5 Bb5! 1.6, 3.25 C6 0.5',
    '0 Bb5 1.6, 1.75 Ab5 0.6, 2.5 Eb5 1.2',
    '0 D5 0.7, 0.75 F5 0.6, 1.5 Bb4 0.4, 2 Bb4 0.6, 2.75 Db5 0.6, 3.5 E5 0.4',
    '0 G5 0.9, 1 Ab5 0.4, 1.5 C5 0.4, 2 Eb5 1.7']
# and the vibraphone answers where it breathes
ANSWER_B = ['', '3 G5- 0.4, 3.5 A5- 0.4', '', '3 F5- 0.4, 3.5 G5- 0.4', '', '3 F5- 0.4, 3.5 Ab5- 0.4', '', '3 Bb4- 0.4, 3.5 D5- 0.4']
# C: hardly anything
QUIET = ['1 D5 0.9, 2 F5 0.9, 3 Bb5 1.9', '1 C5 0.9, 2 Eb5 0.9, 3 Ab5 1.9', '1 D5 0.9, 2 F5 0.9, 3 C6 1.9', '1 C5 0.9, 2 Eb5 0.9, 3 Bb5 1.9',
         '1 Bb4 0.9, 2 Db5 0.9, 3 Gb5 1.9', '1 C5 0.9, 2 F5 0.9, 3 Ab5 1.9', '0.5 G5 1.4, 2 Eb5 0.9, 3 C5 1.4', '0.5 F5 1.4, 2 Eb5 0.4, 2.5 F5 0.4, 3 G5 0.9']


def theme():
    """The vibraphone in `music`."""
    return tune(THEME, 1, 0.66) + tune(HOME, 9, 0.72) + tune(ANSWER_B, 17, 0.55) + tune(QUIET, 25, 0.52) + tune(ANSWER_A, 33, 0.56)


def sung():
    """The soft lead in `music`: B, and far behind the piano the last time."""
    return tune(SONG_B, 17, 0.70) + tune(AGAIN, 33, 0.24)


def led():
    """The tune on the piano, the last eight bars of `music`."""
    return tune(AGAIN, 33, 0.74)


# ---- the bass

LINES = {
    'Abmaj9': '0 Ab1! 1.25, 1.75 Ab1- 0.2, 2.5 Eb2 0.45, 3 Ab2 0.4, 3.5 Eb2- 0.4', 'G7#5': '0 G1! 1.25, 1.75 G1- 0.2, 2.5 F2 0.45, 3 G2 0.4, 3.5 B1- 0.4',
    'Cm9': '0 C2! 1.25, 1.75 C2- 0.2, 2.5 G1 0.45, 3 C2 0.4, 3.5 Eb2- 0.4', 'Cm9+': '0 C2! 1.25, 1.75 C2- 0.2, 2.5 G1 0.45, 3 C2 0.4, 3.5 B1- 0.4',
    'Fm9': '0 F1! 1.25, 1.75 F1- 0.2, 2.5 C2 0.45, 3 F2 0.4, 3.5 A1- 0.4', 'Bb13sus': '0 Bb1! 1.25, 1.75 Bb1- 0.2, 2.5 F2 0.45, 3 Bb2 0.4, 3.5 G2- 0.4',
    'F13': '0 F1! 1.25, 1.75 F1- 0.2, 2.5 C2 0.45, 3 F2 0.4, 3.5 C2- 0.4', 'Bbm9': '0 Bb1! 1.25, 1.75 Bb1- 0.2, 2.5 F2 0.45, 3 Bb1 0.4, 3.5 F2- 0.4',
    'Eb13': '0 Eb2! 1.25, 1.75 Eb2- 0.2, 2.5 Bb1 0.45, 3 Eb2 0.4, 3.5 G1- 0.4', 'Db13': '0 Db2! 1.25, 1.75 Db2- 0.2, 2.5 Ab1 0.45, 3 Db2 0.4, 3.5 Ab1- 0.4',
    'Ebmaj9+': '0 Eb2! 1.25, 1.75 Eb2- 0.2, 2.5 Bb1 0.45, 3 Eb2 0.4, 3.5 D2- 0.4', 'Bb13': '0 Bb1! 1.25, 1.75 Bb1- 0.2, 2.5 F2 0.45, 3 Bb1 0.4, 3.5 D2- 0.4',
    'Bbm9/Eb13': '0 Bb1! 1.2, 1.5 F2- 0.4, 2 Eb2 0.9, 3 Bb1 0.4, 3.5 G1- 0.4', 'Gm7/C7b9': '0 G1! 1.2, 1.5 D2- 0.4, 2 C2 0.9, 3 G1 0.4, 3.5 E1- 0.4',
    'Fm9/Bb13': '0 F1! 1.2, 1.5 C2- 0.4, 2 Bb1 0.9, 3 F2 0.4, 3.5 D2- 0.4', 'Fm9/Bb13sus': '0 F1! 1.2, 1.5 C2- 0.4, 2 Bb1 0.9, 3 Bb1 0.4, 3.5 D2- 0.4'}
HELD = {'Ebmaj9+': 'Eb2', 'Dbmaj9': 'Db2', 'Cbmaj9': 'B1', 'Bbm9': 'Bb1', 'Abmaj9': 'Ab1', 'Bb13sus': 'Bb1'}


def low():
    """The bass of `music`."""
    out = []
    for k, cell in enumerate((A + A2 + B + C + A).split()):
        if 24 <= k < 32:
            # C: one long note, and the last bar walks back
            if k < 31:
                out += bar(f'0 {HELD[cell]} 3.2, 3.5 {HELD[cell]}- 0.4', k + 1, 0.62)
            else:
                out += bar('0 Bb1 1.4, 1.5 Bb1- 0.4, 2 C2 0.4, 2.5 D2 0.4, 3 F2 0.4, 3.5 G2! 0.4', k + 1, 0.70)
        elif k == 15:
            # home, and on to the C of the middle part
            out += bar('0 Eb2! 1.7, 2 Bb1 0.4, 2.5 Eb2- 0.4, 3 D2 0.4, 3.5 B1- 0.4', k + 1, 0.70)
        else:
            out += bar(LINES[cell], k + 1, 0.70)
    return out


# ---- the electric piano

# (beat, length, velocity): two rows that take turns, and a third for bars of two chords
COMPS = (((0, 1.35, 0.62), (1.75, 0.30, 0.42), (2.5, 1.25, 0.56)), ((0, 0.45, 0.60), (1.5, 0.85, 0.58), (2.75, 0.35, 0.44), (3.5, 0.40, 0.40)))
HALVES = ((0, 1.35, 0.60), (1.75, 0.20, 0.40), (2, 1.05, 0.58), (3.25, 0.40, 0.44))


def comps():
    """The electric piano in `music`."""
    out = []
    for k in range(BARS):
        two = [q for q in SONG if q[0] // 4 == k]
        if 24 <= k < 32:
            # C: broken chords in eighths, rising and falling
            notes = chord(two[0][2])
            order = (0, 1, 2, 3, 2, 3, 1, 2)
            out += [(k * 4 + 0.5 * j, 1.4 - 0.1 * j, notes[i] + (12 if j in (3, 5) and i == 3 and notes[i] < 66 else 0), 0.50 if j == 0 else 0.36 + 0.04 * (j % 2)) for j, i in enumerate(order)]
            continue
        for beat, long, loud in HALVES if len(two) > 1 else COMPS[k % 2]:
            name = chord_at(SONG, k * 4 + beat)
            # the last sixteenth before a half bar already belongs to it
            if len(two) > 1 and beat == 1.75:
                name = two[1][2]
            for j, m in enumerate(chord(name)):
                # where the piano has the tune as well, the chords are lower and softer
                if k < 32:
                    out.append((k * 4 + beat, long, m, loud * (1.0 if j == 3 else 0.88)))
                elif j < 3:
                    out.append((k * 4 + beat, long, m, loud * 0.80))
    return out


def held(song, first, last, loud=0.5, up=0):
    """The string machine: long chords from bar to bar."""
    return [(b, long, m + up, loud) for b, long, name in song if first <= b // 4 + 1 <= last for m in chord(name)]


def chops(first, last):
    """The guitar in `music`: three strings high up, short, and dead strokes between."""
    out = []
    for k in range(first - 1, last):
        for beat, long, loud in ((0.75, 0.10, 0.5), (1.25, 0.18, 0.62), (1.75, 0.07, 0.35), (2.25, 0.07, 0.35), (3.25, 0.16, 0.60), (3.75, 0.07, 0.40)):
            name = chord_at(SONG, k * 4 + beat)
            out += [(k * 4 + beat, long, m + (12 if m < 58 else 0), loud) for m in chord(name)[1:]]
    return out


# ---- drums

def beats():
    """The drums of `music` as (beat, piece, velocity)."""
    out = []
    for k in range(BARS):
        b = k * 4
        thin, middle, last = 24 <= k < 32, 16 <= k < 24, k % 8 == 7
        # kick
        if thin:
            out += [(b, 'kick', 0.42)]
        else:
            out += [(b, 'kick', 0.62), (b + 2.5, 'kick', 0.52)] + ([(b + 1.75, 'kick', 0.36)] if k % 2 else [(b + 3.75, 'kick', 0.30)] if k % 4 == 2 else [])
        # two and four
        if thin:
            out += [(b + 3, 'stick', 0.30)]
        elif middle:
            out += [(b + 1, 'snare', 0.36), (b + 3, 'snare', 0.40), (b + 2.25, 'snare', 0.10), (b + 3.75, 'snare', 0.12)]
        else:
            out += [(b + 1, 'stick', 0.46), (b + 3, 'stick', 0.50)] + ([(b + 2.25, 'snare', 0.10)] if k % 2 else [])
        # cymbals
        if thin:
            out += [(b + 0.5 * j, 'pedal' if j % 4 == 2 else 'ride', 0.28 if j % 4 == 2 else 0.20 + 0.06 * (j % 2 == 0)) for j in range(8) if j % 2 == 0]
        else:
            for j in range(16):
                loud = (0.42, 0.10, 0.30, 0.14)[j % 4]
                if j % 2 == 0 or (j + k) % 4 != 1:
                    out.append((b + j / 4, 'hat', loud))
            if middle or k % 4 == 3:
                out = [q for q in out if not (q[0] == b + 3.5 and q[1] == 'hat')] + [(b + 3.5, 'open', 0.30)]
        # shaker
        if not thin:
            out += [(b + j / 4, 'shaker' if j % 2 == 0 else 'shaken', (0.34, 0.16, 0.46, 0.18)[j % 4]) for j in range(16)]
        # the last bar of eight
        if last:
            out = [q for q in out if not (q[0] >= b + 3 and q[1] in ('stick', 'snare', 'kick'))]
            out += [(b + 3, 'snare', 0.36), (b + 3.25, 'snare', 0.18), (b + 3.5, 'high', 0.34), (b + 3.75, 'low', 0.36)]
    out += [(0, 'crash', 0.20), (64, 'crash', 0.24), (96, 'crash', 0.14), (128, 'crash', 0.28)]
    return out


# ---- the fight for the Big One

def big_theme():
    """The theme again: the vibraphone alone, then with the soft lead, a middle part that climbs, and all of it once more."""
    climb = ['0 C5 0.4, 0.5 Eb5 0.4, 1 Ab5! 0.9, 2.5 G5 0.4, 3 Ab5 0.4, 3.5 G5- 0.4', '0 D5 0.4, 0.5 F5 0.4, 1 Bb5! 0.9, 2.5 A5 0.4, 3 Bb5 0.4, 3.5 F5- 0.4',
             '0 Eb5 0.4, 0.5 G5 0.4, 1 C6! 0.9, 2.5 Bb5 0.4, 3 C6 0.4, 3.5 G5- 0.4', '0 F5 0.4, 0.5 Ab5 0.4, 1 D6! 0.9, 2.5 C6 0.4, 3 Bb5 0.4, 3.5 Ab5- 0.4',
             '0 G5! 0.9, 1 Eb5 0.4, 1.5 G5 0.9, 2.5 Bb5 0.4, 3 D6 0.9', '0 C6! 0.9, 1 A5 0.4, 1.5 G5 0.9, 2.5 F5 0.4, 3 G5 0.9',
             '0 Ab5 0.4, 0.5 G5 0.4, 1 Eb5 0.4, 1.5 C5 0.4, 2 Eb5 0.4, 2.5 G5 0.4, 3 Bb5 0.4, 3.5 C6 0.4', '0 Bb5! 1.4, 1.5 Ab5 0.4, 2 G5 0.4, 2.5 F5 0.4, 3 Eb5 0.4, 3.5 F5 0.4']
    call = ['0.5 Bb4 0.4, 1 C5 0.4, 1.5 Eb5! 0.9', '0.5 Bb4 0.4, 1 B4 0.4, 1.5 Eb5! 0.9', '0.5 Bb4 0.4, 1 D5 0.4, 1.5 G5! 0.9', '2 F5 0.4, 2.5 Eb5 0.4, 3 Db5 0.4, 3.5 C5 0.4',
            '0.5 Bb4 0.4, 1 C5 0.4, 1.5 Eb5! 0.9', '2 E5 0.4, 2.5 G5 0.4, 3 Bb5! 0.9', '0 Ab5 0.4, 0.5 G5 0.4, 1 Eb5 0.4, 1.5 C5 0.9', '1 Eb5 0.4, 1.5 F5 0.4, 2 G5 0.4, 2.5 Ab5 0.4, 3 Bb5! 0.9']
    return tune(call, 1, 0.74) + tune(THEME, 9, 0.80) + tune(climb, 17, 0.78) + tune(HOOK + [THEME[7]], 25, 0.84)


def big_sung():
    """The soft lead: with the theme from bar 9 on, an octave below in the middle part."""
    return [(b, l * 1.1, m, v * 0.9) for b, l, m, v in big_theme() if 32 <= b < 64 or 96 <= b] + [(b, l * 1.1, m - 12, v * 0.8) for b, l, m, v in big_theme() if 64 <= b < 96]


# how the bass of the fight goes from one root to the next
STEPS = {'Ab G': 'Bb1', 'G C': 'B1', 'C Bb': 'G1', 'Bb Eb': 'F2', 'Eb Ab': 'G1', 'C F': 'G1', 'F Bb': 'A1', 'Bb Ab': 'G1', 'F G': 'Gb1', 'G Ab': 'Bb1', 'Ab Bb': 'A1', 'Bb C': 'D2',
         'F Ab': 'G1', 'Bb F': 'G1'}


def big_low():
    """Octaves in eighths; the last eighth steps towards the next root."""
    out = []
    for k, (b, long, name) in enumerate(BIG):
        root, after = CHORDS[name][0], CHORDS[BIG[(k + 1) % len(BIG)][2]][0]
        for j in range(long * 2):
            m = s.note(root + '1') + 12 * (j % 2)
            if j == long * 2 - 1 and after != root:
                m = s.note(STEPS[f'{root} {after}'])
            out.append((b + 0.5 * j, 0.40 if j % 2 == 0 else 0.26, m, 0.82 if j % 4 == 0 else 0.68 if j % 2 == 0 else 0.60))
    return out


def big_comps():
    """The piano on the off-beats, pushed at the ends of the bars."""
    out = []
    for k in range(BIG_BARS):
        two = [q for q in BIG if q[0] // 4 == k]
        for beat, long, loud in ((0.5, 0.22, 0.66), (1.5, 0.30, 0.74), (2.5, 0.22, 0.66), (3.25, 0.18, 0.60), (3.75, 0.24, 0.72)):
            # what is pushed belongs to the next bar
            name = chord_at(BIG, (k * 4 + 4) % (BIG_BARS * 4)) if beat == 3.75 else chord_at(BIG, k * 4 + beat)
            out += [(k * 4 + beat, long, m, loud * (1.0 if j == 3 else 0.9)) for j, m in enumerate(chord(name))]
    return out


def big_chops():
    """Sixteenths of the guitar: a few that sound, dead ones between."""
    out = []
    for k in range(BIG_BARS):
        for j, loud in enumerate((0.62, 0, 0.34, 0.60, 0, 0.36, 0.66, 0, 0.34, 0.62, 0.30, 0, 0.66, 0, 0.36, 0.34)):
            if loud:
                name = chord_at(BIG, k * 4 + j / 4)
                out += [(k * 4 + j / 4, 0.17 if loud > 0.5 else 0.06, m + (12 if m < 58 else 0), loud) for m in chord(name)[1:]]
    return out


def big_beats():
    """The drums of the fight. The game adds a kick on every beat while it is cheered and the players clap on two and four: the kit leaves room
    for both."""
    out = []
    for k in range(BIG_BARS):
        b, last, climbs = k * 4, k % 8 == 7, 16 <= k < 24
        out += [(b, 'kick', 0.62), (b + 2, 'kick', 0.56)] + ([(b + 3.5, 'kick', 0.44)] if k % 2 else [(b + 1.5, 'kick', 0.40)])
        out += [(b + 1, 'snare', 0.34), (b + 3, 'snare', 0.36)]
        for j in range(16):
            if j % 4 == 2:
                out.append((b + j / 4, 'open', 0.46))
            else:
                out.append((b + j / 4, 'hat', (0.40, 0.18, 0, 0.24)[j % 4]))
        out += [(b + j / 4, 'shaker' if j % 2 == 0 else 'shaken', (0.40, 0.20, 0.52, 0.24)[j % 4]) for j in range(16)]
        out += [(b + j + 0.5, 'tambourine', 0.40) for j in range(4)] if climbs or k >= 24 else []
        if last:
            out = [q for q in out if not (q[0] >= b + 2 and q[1] in ('snare', 'kick'))]
            out += [(b + 2, 'kick', 0.56), (b + 2.5, 'snare', 0.34), (b + 3, 'snare', 0.40), (b + 3.25, 'high', 0.42), (b + 3.5, 'high', 0.46), (b + 3.75, 'low', 0.50)]
        if k == 23:
            # up to the theme
            out += [(b + 2 + j / 4, 'snare', 0.20 + 0.05 * j) for j in range(4)]
    out += [(0, 'crash', 0.42), (32, 'crash', 0.46), (64, 'crash', 0.40), (96, 'crash', 0.52)]
    return out
