"""The music on paper.

The two loops of a match are the March out of The Nutcracker by P. I. Tchaikovsky (1892, in the public domain), 56 bars of 4/4 in G:

    bars  1-16  A   the fanfare, answered by the strings            (bars  1-16 of the march)
         17-24  B   the same in B, with grace notes high above      (17-24)
         25-40  A   once more, and home                             (25-40)
         41-48  C   E minor: the running sixteenths                 (41-48)
         49-56  B'  as B, the basses an octave lower                (65-72), whose last beat leads into bar 1

The notes were read out of a piano score that its maker has given away under CC0, and held against a four-hand edition of 1918 (see
SOURCES.md). War plays them as they stand, for a band of toys. Peace plays over the same bars and chords at half the pace: dotted figures
are smoothed into even eighths, triplets are left out, and a music box and a celesta take turns.

`MENU` is the Old French Song out of the same composer's Album for the Young (op. 39 no. 16, 1878), for a music box alone.

A melody is text like 'D5:1.5 A4:.5 r:2 | ...': note or notes with +, colon, beats (t is a third of a beat). ! is louder, ? softer. Bars
are parted by |.
"""
import sound as s
from sound import SR

BEAT = 19152                    # samples; 0.434 s, 138 a minute. Halves, thirds, quarters and eighths of it are whole samples
BARS = 56
N = BARS * 4 * BEAT             # 4 290 048 samples, 97.28 s


def seconds(beat):
    return beat * BEAT / SR


def line(text, bar=1, up=0, style='n', loud=0.72, beats=4.0):
    """Reads a melody that begins in a bar (counted from 1): (beat, beats, midi, velocity, style)."""
    out, beat = [], (bar - 1) * beats
    for measure in text.strip().strip('|').split('|'):
        begin = beat
        for word in measure.split():
            marks = 0.12 * word.count('!') - 0.15 * word.count('?')
            names, _, long = word.replace('!', '').replace('?', '').partition(':')
            long = 1 / 3 if long == 't' else float(long)
            if names != 'r':
                out += [(round(beat, 5), long, s.note(name) + up, min(1.0, max(0.1, loud + marks)), style) for name in names.split('+')]
            beat += long
        if abs(beat - begin - beats) > 1e-6:
            raise ValueError(f'a bar of {beat - begin} beats: {measure}')
        beat = round(beat)
    return out


def steps(text, bar=1, each=0.25, loud=(0.30, 0.58, 0.92)):
    """A pattern of strokes: x a stroke, X an accent, o a ghost, anything else silence; spaces are only for the eye."""
    return [(round((bar - 1) * 4 + k * each, 5), loud['oxX'.index(c)]) for k, c in enumerate(text.replace(' ', '')) if c in 'oxX']


def arranged(parts, loud=0.72, up=0):
    """Several texts, each from its bar on: {bar: text}."""
    return sorted(note for bar, text in parts.items() for note in line(text, bar, up, loud=loud))


# ---- harmony: one chord for each beat, as chord/bass

KINDS = {'G': 'G B D', 'Em': 'E G B', 'Bm': 'B D F#', 'Am': 'A C E', 'Am7': 'A C E G', 'D': 'D F# A', 'D7': 'D F# A C', 'C': 'C E G', 'B': 'B D# F#',
         'B7': 'B D# F# A', 'F#o': 'F# A C', 'F#m7b5': 'F# A C E', 'E7': 'E G# B D', 'A7': 'A C# E G', 'A': 'A C# E'}
_FANFARE = 'G/G G/G Em/E Em/E | Bm/B G/G Em/E Em/E | G/G G/G Em/E Em/E | Bm/B G/G Em/E Em/E'
_A1 = _FANFARE + '''| Am/A Am/A Am/C D7/D | G/G G/G G/B C/C | F#o/A B7/B Em/B Em/E | Am/A Am/C D/D D/D'''
_A2 = _FANFARE + '''| Am/A Am/A Am/C D7/D | Bm/B Bm/B Bm/D Em/E'''
_B = '''B/B B/B Em/E Em/E | Am7/E Am/C B7/B B7/B | Em/E Em/G Am/A Am/C | F#o/A F#m7b5/F# B/D# B/B
| B/B B/B Em/E Em/E | Am7/E Am/C B7/B B7/F# | Em/E Em/E Am/A Am/A | D/F# D/D Bm/B D7/F#'''
_C = '''Em/E Em/E Em/E E7/D | A7/C# F#m7b5/C Em/B B7/A | Em/E Em/E Em/E E7/D | A/C# Am/C Em/B Em/E'''
CHORDS = ' | '.join((_A1, _A2, 'C/C Am/A D7/D G/B | Em/E Am/A B/B B/B', _B, _A1, _A2, 'C/C Am/A D7/D D7/F# | G/B Am/A G/G G/G', _C, _C, _B))


def chords(text=CHORDS):
    """(beat, beats, pitch class of the bass, pitch classes of the chord), beats of the same chord joined within a bar."""
    out = []
    for k, bar in enumerate(text.replace('\n', ' ').split('|')):
        words = bar.split()
        if len(words) != 4:
            raise ValueError(f'bar {k + 1}: {bar}')
        for j, word in enumerate(words):
            kind, _, bass = word.partition('/')
            row = (s.note(bass + '2') % 12, [s.note(t + '2') % 12 for t in KINDS[kind].split()])
            if j and out[-1][2:] == row:
                out[-1] = (out[-1][0], out[-1][1] + 1, *row)
            else:
                out.append((4.0 * k + j, 1.0, *row))
    return out


def chord_at(rows, beat):
    return next(row for row in reversed(rows) if row[0] <= beat + 1e-6)


def bass_at(pc, low):
    """The nearest note of that name from `low` upwards."""
    return low + (pc - low) % 12


# ---- war: the march as it is written

_BRASS = 'G4+B4+D5:1! G4+B4+D5:t G4+B4+D5:t G4+B4+D5:t G4+B4+E5:1! G4+B4+E5:1 | F#4+B4+F#5:1! G4+B4+D5:1 G4+B4+E5:2'
_BRASS_B = 'B3+D#4+B4:1! B3+D#4+B4:t B3+D#4+B4:t B3+D#4+B4:t B3+E4+G4:1! G3+B3+E4:1'
_BRASS_24 = 'r:4 | r:3 A4+C5+D5:t A4+C5+D5:t A4+C5+D5:t'
BRASS = {1: _BRASS, 3: _BRASS, 9: _BRASS, 11: _BRASS, 17: _BRASS_B, 21: _BRASS_B, 23: _BRASS_24, 25: _BRASS, 27: _BRASS, 33: _BRASS, 35: _BRASS,
         49: _BRASS_B, 53: _BRASS_B, 55: _BRASS_24,
         # the ends of the phrases, which everybody plays
         8: 'r:3 F#4+A4+D5:1!', 16: 'r:3 F#4+B4+D#5:1!', 32: 'r:3 F#4+A4+D5:1!', 40: 'r:2 G4+B4+D5:1 G4+B4+D5:1!'}

_RUN = '''C5:.75 D5:.25 C5:.75 B4:.25 A4:.75 G4:.25 F#4:.75 D4:.25 | B4:.75 C5:.25 B4:.75 A4:.25 G4:.75 F#4:.25 E4:.75 G4:.25
| F#4:.75 E4:.25 D#4:.75 A4:.25 G4:.75 F#4:.25 E4:.75 B4:.25 | C5:.75 B4:.25 A4:.75 G4:.25 D5:.5 A5:.125 B5:.125 C6:.125 C#6:.125 D6:1!'''
_RISE = '''C5:.75 D5:.25 C5:.75 B4:.25 A4:.75 G4:.25 F#4:.75 A4:.25 | D5:.75 E5:.25 D5:.75 C5:.25 B4:.75 A4:.25 G4:.75 B4:.25'''
_UP = 'r:3.75 E4:.25'
RUN = {4: _UP, 5: _RUN, 12: _UP, 13: _RISE,
       15: '''E5:.75 D5:.25 C5:.75 E5:.25 F#5:.75 E5:.25 D5:.75 F#5:.25 | G5:.75 F#5:.25 E5:.75 F#5:.25 D#5:.5 F#5:.125 G5:.125 A5:.125 A#5:.125 B5:1!''',
       28: _UP, 29: _RUN, 36: _UP, 37: _RISE,
       39: '''E5:.75 D5:.25 C5:.75 E5:.25 F#5:.75 E5:.25 D5:.75 F#5:.25 | G5:.75 F#5:.25 E5:.75 F#5:.25 G5:.5 D6:.125 E6:.125 F6:.125 F#6:.125 G6:1!'''}
# the voice between, long notes under the strings
INNER = {5: 'E4:3 A3:1 | D4:3 G3:1 | C4:1 F#3:1 B3:2 | E4:2 A4:2', 13: 'E4:3 A3:1 | F#4:3 B3:1 | G4:1 A4:2 B4:1 | B4:1 C5:1 F#4:2',
         29: 'E4:3 A3:1 | D4:3 G3:1 | C4:1 F#3:1 B3:2 | E4:2 A4:2', 37: 'E4:3 A3:1 | F#4:3 B3:1 | G4:1 A4:3 | C5:1 B4:1 B4:2'}

_LOW = '''A2:.5 G#2:.5 A2:.5 B2:.5 C3:.5 C#3:.5 D3:.5 F#2:.5 | G2:.5 F#2:.5 G2:.5 A2:.5 A#2:.5 B2:.5 C3:.5 E2:.5
| A2:.5 A#2:.5 B2:.5 C3:.5 C#3:.5 D#3:.5 E3:.5 G3:.5 | A3:.5 B3:.5 C4:.5 C#4:.5 D3:1! D3:1!'''
_LOW_RISE = 'A2:.5 G#2:.5 A2:.5 B2:.5 C3:.5 C#3:.5 D3:.5 C3:.5 | B2:.5 A#2:.5 B2:.5 C3:.5 D3:.5 D#3:.5 E3:.5 D3:.5'
_LOW_B = '''r:4 | E3:1 C3:1 B2:.5 B2:.5 C#3:.5 D#3:.5 | E3:.5 F#3:.5 G3:.5 G#3:.5 A3:.5 B3:.5 C4:.5 B3:.5 | A3:.5 G3:.5 F#3:.5 E3:.5 D#3:.5 C#3:.5 B2:1
| r:4 | E3:1 C3:1 B2:1 F#2:1 | E3:1 E3:1 A3:1 A2:1 | F#3:.5 E3:.5 D3:.5 C3:.5 B2:.5 A2:.5 G2:.5 F#2:.5'''
# under the fanfare the score has no bass; the toys keep step on it
_STEP = 'G2:1! D2:1 E2:1! B2:1 | B2:1! G2:1 E2:1! E2:1'
LOW = {1: _STEP, 3: _STEP, 5: _LOW, 9: _STEP, 11: _STEP, 13: _LOW_RISE,
       15: 'C3:.5 B2:.5 A2:.5 C3:.5 D3:.5 C3:.5 B2:.5 D3:.5 | E3:.5 G3:.5 A3:.5 A#3:.5 B2:1! B2:1!', 17: _LOW_B, 25: _STEP, 27: _STEP, 29: _LOW, 33: _STEP, 35: _STEP,
       37: _LOW_RISE, 39: 'C3:.5 B2:.5 A2:.5 C3:.5 D3:.5 E3:.5 F#3:.5 D3:.5 | B2:.5 B3:.5 A3:.5 D3:.5 G2:1! G2:1!', 49: _LOW_B}
# C: a held E with the line that sinks beside it
_DRONE = '''E3+G3:.5 E3+G3:.5 E3+G3:.5 E3+G3:.5 E3+G3:.5 E3+G3:.5 E3+G#3:.5 E3+G#3:.5 | E3+A3:.5 E3+A3:.5 E3+F#3:.5 E3+F#3:.5 E3+G3:.5 E3+G3:.5 E3+F#3:.5 E3+F#3:.5
| E3:.5 E3:.5 E3:.5 E3:.5 E3+G3:.5 E3+G3:.5 E3+G#3:.5 E3+G#3:.5 | E3+A3:.5 E3+A3:.5 E3+A3:.5 E3+A3:.5 E3+B3:.5 E3+B3:.5 E3+B3:.5 E3:.5'''
DRONE = {41: _DRONE, 45: _DRONE}
_SINK = 'E4:3 D4:1 | C#4:1 C4:1 B3:1 A3:1 | E4:3 D4:1 | C#4:1 C4:1 B3:2'
SINK = {41: _SINK, 45: _SINK}
_CHASE = '''G6:.25 G6:.25 G6:.25 G6:.25 F#6:.25 E6:.25 D6:.25 C6:.25 B5:.25! B5:.25 B5:.25 B5:.25 B5:.25 C6:.25 B5:.25 C6:.25
| A5:.25! A5:.25 A5:.25 A5:.25 A5:.25 B5:.25 A5:.25 B5:.25 G5:.25! A5:.25 F#5:.25 G5:.25 E5:.25 F#5:.25 D#5:.25 F#5:.25
| G5:.25! G5:.25 G5:.25 G5:.25 F#5:.25 E5:.25 D5:.25 C5:.25 B4:.25! B4:.25 B4:.25 B4:.25 B4:.25 C5:.25 B4:.25 C5:.25
| A4:.25! A4:.25 A4:.25 A4:.25 A4:.25 B4:.25 A4:.25 B4:.25 G4:.25! A4:.25 F#4:.25 G4:.25 '''
CHASE = {41: _CHASE + 'E5:.25 G5:.25 B5:.25 E6:.25', 45: _CHASE + 'E4:.25 F#4:.25 G4:.25 B4:.25'}

# B: what flutes and clarinets call above the brass, every note with a short one half a step below it
_CALLS = '''r:3 E5+B5:1! | B4+G5:1! B4+E5:1 E4+C5:1 E4+A4:1 | F#4+C5:1 C5+E5:1 B4+F#5:1 D#5+F#5+B5:1!'''
_FALLS = '''r:2.5 C5:.5 B4:.5 A4:.5 | G4:.5 F#5:.5 E5:.5 D5:.5 C5:.5 B4:.5 A4:.5 G4:.5 | A4+D5:1! A4+F#5:1! F#5+D6:1! r:1'''
CALLS = {18: _CALLS, 22: _FALLS, 50: _CALLS, 54: _FALLS}
GRACED = {(18, 3): 'A#5', (19, 0): 'F#5', (19, 1): 'D#5', (19, 2): 'B4', (19, 3): 'G#4', (20, 0): 'B4', (20, 1): 'D#5', (20, 2): 'E#5', (20, 3): 'A#5', (24, 0): 'C#5', (24, 1): 'E#5', (24, 2): 'C#6'}

# ---- the drums of war, sixteen steps to a bar

SNARE_FANFARE = ('X..ox.xox.o.x.o.', 'X..ox.o.xooox.xx')
SNARE_RUN = ('X.ooxo.oX.ooxo.o', 'X.ooxo.oX.ooxoxo')
SNARE_CHASE = ('x.o.o.o.x.o.o.oo', 'x.o.o.o.x.o.ooxo')
BASS_DRUM = ('X.......x.......', 'X.......x.....o.')

# ---- peace: the same bars, unhurried

_P_FANFARE = 'D5:1 r:.5 D5:.5? E5:2 | F#5:1 D5:1 E5:2'
_P_RUN = '''C5:.5 D5:.5? C5:.5 B4:.5? A4:.5 G4:.5? F#4:.5 D4:.5? | B4:.5 C5:.5? B4:.5 A4:.5? G4:.5 F#4:.5? E4:.5 G4:.5?
| F#4:.5 E4:.5? D#4:.5 A4:.5? G4:.5 F#4:.5? E4:.5 B4:.5? | C5:.5 B4:.5? A4:.5 G4:.5? D5:1 F#5:.5? A5:.5?'''
_P_RISE = '''C5:.5 D5:.5? C5:.5 B4:.5? A4:.5 G4:.5? F#4:.5 A4:.5? | D5:.5 E5:.5? D5:.5 C5:.5? B4:.5 A4:.5? G4:.5 B4:.5?'''
_P_B = '''B4:1 r:.5 B4:.5? G4:1 E4:1 | r:1 C5:.5? E5:.5? B5:2 | G5:1 E5:1 C5:1 A4:1 | C5:1 E5:1 F#5:1 B5:1
| B4:1 r:.5 B4:.5? G4:1 E4:1 | r:2.5 C5:.5? B4:.5 A4:.5? | G4:.5 F#5:.5 E5:.5 D5:.5? C5:.5 B4:.5? A4:.5 G4:.5? | D5:1 F#5:1 D6:1 r:1'''
PEACE_BOX = {1: _P_FANFARE, 3: _P_FANFARE, 5: _P_RUN, 9: _P_FANFARE, 11: _P_FANFARE, 13: _P_RISE,
             15: 'E5:.5 D5:.5? C5:.5 E5:.5? F#5:.5 E5:.5? D5:.5 F#5:.5? | G5:.5 F#5:.5? E5:.5 F#5:.5? D#5:1 F#5:.5? B5:.5?', 49: _P_B}
PEACE_CELESTA = {17: _P_B, 25: _P_FANFARE, 27: _P_FANFARE, 29: _P_RUN, 33: _P_FANFARE, 35: _P_FANFARE, 37: _P_RISE,
                 39: 'E5:.5 D5:.5? C5:.5 E5:.5? F#5:.5 E5:.5? D5:.5 F#5:.5? | G5:.5 F#5:.5? E5:.5 F#5:.5? G5:1 B5:.5? D6:.5?'}
# the running figure walks
_P_C = '''G5:1 F#5:.5 D5:.5? B4:1 B4:.5? C5:.5? | A4:1 A4:.5? B4:.5? G4:.5 F#4:.5? E4:.5 D#4:.5?
| G5:1 F#5:.5 D5:.5? B4:1 B4:.5? C5:.5? | A4:1 A4:.5? B4:.5? '''
PEACE_WALK = {41: _P_C + 'G4:.5 F#4:.5? E5:1', 45: _P_C + 'G4:.5 F#4:.5? G4:.5 B4:.5?'}
# a flute sings along where the celesta has the tune
PEACE_FLUTE = {17: 'r:4 | r:2 B4:2 | G4:2 A4:2 | A4:2 F#4:2 | r:4 | A4:2 B4:2 | G4:2 E4:2 | A4:2 F#4:1 A4:1', 25: 'B4:4 | r:4 | B4:4 | r:2 G4:2 | E5:3 D5:1 | D5:3 C5:1 | C5:1 B4:3 | A4:2 A4:2',
               33: 'B4:4 | r:4 | B4:4 | r:2 G4:2 | E5:3 D5:1 | F#5:3 E5:1 | G5:1 E5:1 A5:2 | G5:1 C5:1 B4:2'}

# ---- the menu: 32 bars of 2/4 in G minor, one voice of it, and the plain accompaniment

_SONG = '''G4:.5 A4:.5 Bb4:.5 C5:.5 | D5:1.5 D5:.5 | C5:.5 D5:.5 Eb5:.5 C5:.5 | D5:1.5 D5:.5 | C5:.5 D5:.5 Eb5:.5 C5:.5 | D5:.5 Eb5:.25 D5:.25 C5:.5 Bb4:.5 | A4:1.75 G4:.25'''
_SONG_B = '''G4:1 G4:.5 A4:.5 | Bb4:1.5 Bb4:.5 | C5:1 C5:1 | A4:1.5 A4:.5 | D5:1.5 D5:.5 | Eb5:.5 F5:.25 Eb5:.25 D5:.5 C5:.5 | Bb4:1 A4:.5 G4:.5 | F#4+A4:1.5 D4:.5'''
MENU = f'{_SONG} | G4:1.5 D4:.5 | {_SONG} | G4:2 | {_SONG_B} | {_SONG} | G4:1.5 D4:.5'
_UNDER = '''G3+Bb3:.5? C4:.5? D4:.5? C4:.5? | G3+Bb3:2? | G3+Eb4:1? C4:1? | Bb3:1? G3:1? | G3+Eb4:1? C4:1? | Bb3:1? G3:1?'''
_UNDER_B = '''C3:.5? G3:.5? C4:.5? Eb4:.5? | G2:.5? G3:.5? C4:.5? Eb4:.5? | C3:.5? G3:.5? C4:.5? Eb4:.5? | D3:.5? A3:.5? C4:.5? F#4:.5?
| G3+Bb3:.5? D4:.5? G4:.5? r:.5 | C4+Eb4+G4:2? | D4+G4:1? r:1 | D4:1? D3:1?'''
MENU_LOW = f'''{_UNDER} | F#3+C4:1? D3:1? | G3+Bb3:1? G2:1? | {_UNDER} | F#3+C4:1? D3:1? | G3+Bb3:2? | {_UNDER_B} | {_UNDER} | C3+G3+Eb4:1? D3+F#3+D4:1? | G2+D3+Bb3:2?'''
MENU_BARS = 32
MENU_BEAT = 40320               # samples, 0.914 s: 65.6 a minute
MENU_N = MENU_BARS * 2 * MENU_BEAT
