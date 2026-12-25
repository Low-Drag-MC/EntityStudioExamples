"""The music on paper: 24 bars of 4/4 in D minor, a beat of 0.9 s (66.7 a minute), so 86.4 s. All four loops are played over these
same bars and chords; that is why the game can fade from one to another wherever they are.

    A   1-8     the theme goes down with the bass, D C Bb A G F E A, and asks
    A'  9-16    the same way, but it climbs back: Bb C D
    B   17-24   the wide view: F, higher and higher, and a turn on A that leads into bar 1

`music_rest` is a piece of its own: 16 bars that carry the theme from D minor into D major, and end.

A melody is text like 'D5:1.5 A4:.5 r:2/v | ...': note, colon, beats, slash, style. ! is loud, ? soft. Bars are parted by |.
"""
import numpy as np

import sound as s
from sound import SR

BEAT = 39690                    # samples, a step of the giant is two of them
BARS = 24
N = BARS * 4 * BEAT             # 3 810 240 samples, 86.4 s
REST_BARS = 16
REST = (REST_BARS * 4 + 3) * BEAT


def seconds(beat):
    return beat * BEAT / SR


def line(text, bar=1, up=0, style='n', loud=0.72):
    """Reads a melody that begins in a bar (counted from 1): (beat, beats, midi, velocity, style)."""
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


def steps(text, bar=1, each=0.25, loud=(0.40, 0.66, 0.95)):
    """A pattern of hits: x a hit, X an accent, o a ghost, anything else silence; spaces and | are only for the eye."""
    return [(round((bar - 1) * 4 + k * each, 5), loud['oxX'.index(c)])
            for k, c in enumerate(text.replace(' ', '').replace('|', '')) if c in 'oxX']


# ---- harmony: (from beat, beats, bass, tones of the chord)

KINDS = {'Dm': 'D F A', 'Am': 'A C E', 'Bb': 'Bb D F', 'F': 'F A C', 'Gm': 'G Bb D', 'C': 'C E G', 'Asus': 'A D E', 'A': 'A C# E',
         'Em7b5': 'E G Bb D', 'D': 'D F# A', 'G': 'G B D', 'Bm': 'B D F#', 'Em': 'E G B', 'Gmaj': 'G B D F#'}
LOOP = '''Dm/D | Am/C | Bb/Bb | F/A | Gm/G | Dm/F | C/E | Asus/A A/A
| Dm/D | Am/C | Bb/Bb | F/A | Gm/G | Bb/Bb | C/C | Dm/D
| F/F | C/E | Dm/D | Bb/Bb | F/A | Gm/G | Gm/Bb Em7b5/G | Asus/A A/A'''
HOME = '''Dm/D | Am/C | Bb/Bb | F/A | Gm/G | Dm/F | Em7b5/G | Asus/A A/A
| D/D | A/C# | G/B | D/A | G/G | D/F# | Em/G A/A | D/D'''


def chords(text):
    out = []
    for k, bar in enumerate(text.replace('\n', ' ').split('|')):
        words = bar.split()
        for j, word in enumerate(words):
            kind, _, bass = word.partition('/')
            out.append((4.0 * k + 4.0 * j / len(words), 4.0 / len(words), s.note(bass + '2') % 12, [s.note(t + '2') % 12 for t in KINDS[kind].split()]))
    return out


def bass_at(pc, low):
    """The nearest note of that name from `low` upwards."""
    return low + (pc - low) % 12


def voices(rows, low, high, parts):
    """Spreads each chord over some voices between two notes so that each moves as little as it can."""
    out, last = [], None
    for beat, beats, _, tones in rows:
        pool = [m for m in range(low, high + 1) if m % 12 in tones]
        best, choice = None, None
        for pick in _picks(pool, parts):
            have = {m % 12 for m in pick}
            miss = len([t for t in tones[:3] if t not in have])
            gaps = [b - a for a, b in zip(pick, pick[1:])]
            price = 9 * miss + sum(4 for g in gaps if g < 3) + sum(max(0, g - 9) for g in gaps)
            if last is not None:
                price += sum(abs(a - b) for a, b in zip(pick, last))
            else:
                price += abs(np.mean(pick) - (low + high) / 2)
            if best is None or price < best:
                best, choice = price, pick
        out.append((beat, beats, choice))
        last = choice
    return out


def _picks(pool, parts):
    if parts == 0:
        yield ()
        return
    for k in range(len(pool) - parts + 1):
        for more in _picks(pool[k + 1:], parts - 1):
            yield (pool[k], *more)


# ---- the theme

THEME = '''D5:1.5! A4:.5 D5:1 E5:1 | E5:2.5! C5:.5 A4:1 | D5:1.5 C5:.5 Bb4:1 D5:1 | C5:3 r:1
| Bb4:1.5 A4:.5 Bb4:1 D5:1 | F5:2! E5:.5 D5:.5 A4:1 | C5:1.5 D5:.5 E5:1 G5:1 | D5:2 C#5:2
| D5:1.5! A4:.5 D5:1 E5:1 | G5:1! F5:.5 E5:.5 C5:2 | D5:1.5 E5:.5 F5:1 D5:1 | A5:3! G5:.5 F5:.5
| G5:1.5 F5:.5 D5:1 Bb4:1 | D5:1.5 F5:.5 Bb5:2! | A5:1 G5:1 E5:1 G5:1 | F5:1 E5:.5 D5:2.5
| C5:1 F5:1 A5:2! | G5:1.5 E5:.5 C5:2 | F5:1 A5:1 D6:2! | Bb5:1.5 A5:.5 F5:2
| A5:1.5 G5:.5 F5:1 C5:1 | D5:1 G5:1 Bb5:1! A5:1 | G5:1.5 F5:.5 D5:1 E5:1 | E5:2 C#5:2'''

# a second voice under or against it: moves where the theme stands still
AGAINST = '''A3:2 F4:2 | C4:1 E4:1 A4:1 G4:1 | F4:3 D4:1 | A4:1 G4:1 F4:1 E4:1 | D4:3 G4:1 | A4:1 D4:1 F4:2 | G4:2 C4:1 E4:1 | A3:1 D4:1 E4:1 E4:1
| F4:2 A4:2 | E4:1 G4:1 A4:1 G4:1 | F4:2 Bb4:2 | C5:1 A4:1 F4:1 A4:1 | Bb4:2 G4:2 | F4:1 Bb4:1 D5:1 C5:1 | C5:2 G4:1 C4:1 | D4:1 A4:1 F4:2
| A4:2 F4:1 E4:1 | E4:1 G4:1 C5:1 Bb4:1 | A4:2 F4:1 A4:1 | D4:1 F4:1 Bb4:1 C5:1 | C5:2 A4:2 | Bb4:2 G4:1 D4:1 | G4:2 Bb4:2 | A4:1 D4:1 E4:2'''

# ---- before it wakes, and between dangers: much of this is silence

STILL_ZITHER = '''D4:1.5 A3:.5? D4:2/v | E4:3/v C4:1? | r:4 | r:2 F3:.5? A3:.5? C4:1/v | Bb3:1.5 A3:.5? Bb3:1 D4:1/v | F4:2/v E4:.5? D4:.5? A3:1 | r:4 | A3:1? D4:1? C#4:2/v
| r:4 | r:1 G4:1/v E4:.5? C4:1.5/v | r:4 | C5:1.5/v A4:.5? F4:2 | r:4 | r:2 D4:.5? F4:.5? Bb4:1/v | r:4 | F4:1 E4:.5? D4:2.5/v
| r:2 A4:2/v | G4:1.5/v E4:.5? C4:2 | r:4 | r:1 Bb4:1/v A4:.5? F4:1.5/v | r:4 | D4:1? G4:1? Bb4:2/v | r:4 | E4:2/v C#4:2?'''
STILL_LOW = '''D2:4 | r:4 | Bb2:4? | r:4 | G2:4 | r:4 | E2:4? | A2:4 | D2:4 | r:4 | r:4 | A2:4? | G2:4 | r:4 | r:4 | D2:4
| F2:4 | r:4 | D2:4? | r:4 | A2:4? | r:4 | r:4 | A2:4'''
STILL_FLUTE = '''r:4 | r:4 | r:1 D5:3/s | C5:3 r:1 | r:4 | r:4 | r:1 E5:2/s G5:1/g | E5:2.5? r:1.5
| r:2 D5:.5 F5:1.5/s | E5:3 r:1 | r:1 D5:3/s | r:4 | r:1 D5:1/s Bb4:2 | D5:2.5? r:1.5 | r:1 E5:3/s | D5:2? r:2
| r:4 | r:4 | r:1 F5:1/s A5:2/g | F5:3 r:1 | r:1 C5:3/s | r:4 | r:1 D5:1/s E5:2 | E5:1.5 C#5:2.5?'''

# ---- it walks

# the bass circles around its note: R the root, u the half tone above it (short), v the one below, 5 the fifth, o the octave
WALK = ('R...R.R.', 'R...R.u.', 'R...R.5.', 'R.R.v.R.')
# a low pipe that slides down half a tone
CALL = '''r:4 | r:4 | r:4 | r:2 F4:1/s? E4:1? | r:4 | r:4 | r:2 G4:2/s | F4:1 E4:3 | r:4 | r:4 | r:4 | r:2 Bb4:1/s? A4:1? | r:4 | r:4 | r:2 G4:2/s | A4:1 D4:3
| r:4 | r:4 | r:4 | r:2 F4:1/s? D4:1? | r:4 | r:4 | r:2 G4:2/s | A4:1 E4:3'''
SWELL = {4: 'A2 C3', 8: 'A2 E3', 12: 'A2 F3', 16: 'D3 A3', 20: 'Bb2 F3', 24: 'A2 E3'}

# ---- the drums, sixteen steps of a quarter beat to a bar

BIG_WALK = 'X.......x.......'
BIG_CLIMB = ('X..x..x.X...x...', 'X..x..x.X..x..x.', 'X..x..x.X...x...', 'X..x..x.X.x.x.xx')
STICKS_CLIMB = ('..o.x.o...o.x.oo', '..o.x.o...o.x.oo', '..o.x.oo..o.x.oo', '..o.x.oox.oox.xx')
BIG_LAST = ('X..x..X.X..x..x.', 'X..x..X.X..x.xx.', 'X..x..X.X..x..x.', 'X..x..X.X.x.X.XX')
STICKS_LAST = ('o.xoo.xoo.xoo.xo', 'o.xoo.xoo.xoo.xo', 'o.xoo.xoo.xoo.xo', 'o.xoo.xoxoxoxxxx')

# strings that drive on: three, three and two sixteenths; R the bass note, o its octave, 5 its fifth, m the chord above
DRIVE = 'RoRRoRRoRRoRRo5o'
DRIVE_B = 'Ro5Ro5RoRo5Ro5oo'

# ---- afterwards

REST_ZITHER = '''D5:1.5/v A4:.5? D5:1 E5:1 | E5:2.5/v C5:.5? A4:1 | D5:1.5/v C5:.5? Bb4:1 D5:1 | C5:3/v r:1 | r:2 D4:.5? G4:.5? Bb4:1 | r:2 F4:.5? A4:.5? D5:1 | r:4 | r:2 E4:.5? A4:.5? C#5:1
| r:4 | r:2 C#4:.5? E4:.5? A4:1 | r:4 | r:2 D4:.5? F#4:.5? A4:1 | r:2 G4:.5? B4:.5? D5:1 | r:2 F#4:.5? A4:.5? D5:1 | r:4 | D4:.5? A4:.5? D5:.5? F#5:.5? A5:2/v?'''
REST_FLUTE = '''r:4 | r:4 | r:4 | r:4 | Bb4:1.5/s A4:.5 Bb4:1 D5:1 | F5:2/g E5:.5 D5:.5 A4:1 | Bb4:1.5 D5:.5 E5:1 G5:1 | D5:2 C#5:2
| r:4 | r:4 | r:4 | r:4 | r:4 | r:4 | r:4 | r:2 D5:2/s?'''
REST_STRINGS = '''r:4 | r:4 | r:4 | r:4 | r:4 | r:4 | r:4 | r:4
| D5:1.5! A4:.5 D5:1 E5:1 | E5:2.5! C#5:.5 A4:1 | D5:1.5 C#5:.5 B4:1 D5:1 | A4:3 A4:1 | B4:1.5 A4:.5 B4:1 D5:1 | F#5:2! E5:.5 D5:.5 A4:1 | B4:1.5? D5:.5? C#5:1? E5:1? | D5:4?'''
