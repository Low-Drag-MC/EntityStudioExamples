"""Thunder Parade: monsters marching home as heroes, folk metal in D minor that ends in E major. 160 beats a minute.

bar  0- 1   sticks
     2- 9   intro    a jig on the guitars: Dm C Bb A, first against single blows, then with everything
    10-17   verse    gallop: Dm Dm C Dm | F C Gm A, a low choir
    18-21   bridge   climbing: Bb C F A
    22-29   chorus   Dm Bb F C | Dm Bb C Dm
    30-33   bridge   a marching drum, far away singing: Dm Bb Gm A
    34-41   solo     guitar: Dm Bb F C | Gm Dm Bb B, and the B lifts it all a tone
    42-49   chorus   in E minor
    50-51   ending   blows on C D B, then E major rings
"""
import numpy as np

import players as p
import sound as s
from song import Score, glue, line, steps, with_room
from sound import db, eq

SCORE = S = Score('thunder_parade', {'en_us': 'Thunder Parade', 'zh_cn': '雷霆大游行'}, 160, 52, swing=0.0, ring=3.4, seed=13)
BALANCE = {'drums': -17.5, 'bass': -20.0, 'guitar': -18.5, 'voice': -17.8, 'extra': -23.5}
PREVIEW = 42
EVENTS = dict(guitars=(('lead', 'solo'), ('theme', 'riff'), ('gallop', 'riff'), ('soft', 'riff')))

S.section('intro', 0, 'drums', 0.5, ['drums'])
S.section('intro', 2, 'guitar', 0.6, ['guitar', 'drums'])
S.section('verse', 10, 'voice', 0.6, ['voice', 'bass'])
S.section('bridge', 18, 'voice', 0.7, ['voice', 'drums'])
S.section('chorus', 22, 'voice', 0.9, ['voice', 'guitar', 'drums'])
S.section('bridge', 30, 'drums', 0.4, ['drums', 'voice'])
S.section('solo', 34, 'guitar', 0.85, ['guitar', 'drums'])
S.section('chorus', 42, 'voice', 1.0, ['voice', 'guitar', 'drums'])
S.section('ending', 50, 'all', 1.0, ['guitar', 'voice', 'drums'])


def bars(part, first, texts, **more):
    for k, text in enumerate(texts):
        S.add(part, line(text, (first + k) * 4, **more))


# ---- the imp, and the blob under him

ROOT = {'D': 38, 'Bb': 46, 'F': 41, 'C': 48, 'G': 43, 'A': 45, 'B': 47, 'E': 40, 'C2': 48, 'D2': 50}
LOW = {'D': 26, 'Bb': 34, 'F': 29, 'C': 36, 'G': 31, 'A': 33, 'B': 35, 'E': 28, 'D2': 38}


def ride(bar, chord, text, low=None):
    """A bar of guitar in sixteenths: X a chord that rings to the next one, x a short chord, m the palm on the string."""
    text = text.replace(' ', '')
    root = ROOT[chord]
    marks = [k for k, c in enumerate(text) if c != '.'] + [16]
    for k, after in zip(marks, marks[1:]):
        c, beat, long = text[k], bar * 4 + k / 4, (after - k) / 4
        if c == 'm':
            S.add('gallop', [(beat, min(long, 0.4), m, 0.85, 'm') for m in (root, root + 7)])
        else:
            S.add('gallop', [(beat, long if c == 'X' else min(long, 0.4), m, 1.0, 'o') for m in (root, root + 7, root + 12)])
    low = LOW[low or chord]
    for k, after in zip(marks, marks[1:]):
        S.add('bass', [(bar * 4 + k / 4, (after - k) / 4, low, 0.75 + 0.2 * (text[k] != 'm'), 'f' if text[k] == 'm' else 's')])


GALLOP, STOP, SONG, HOLD = 'x.mm m.mm m.mm x.mm', 'x.mm m.mm X... X...', 'X..... X. X... m.mm', 'X....... ........'
THEME = ['D5:.5! A4:.5 D5:.5 E5:.5 F5:1/v! E5:.5 D5:.5', 'E5:.5! C5:.5 G4:.5 C5:.5 E5:1/v! D5:.5 C5:.5',
         'D5:.5! Bb4:.5 F4:.5 Bb4:.5 D5:1/v! C5:.5 Bb4:.5', 'A4:.5! C#5:.5 E5:.5 G5:.5 F5:.5 E5:.5 C#5:1/v']
THIRD = ['F5:.5! D5:.5 F5:.5 G5:.5 A5:1/v! G5:.5 F5:.5', 'G5:.5! E5:.5 C5:.5 E5:.5 G5:1/v! F5:.5 E5:.5',
         'F5:.5! D5:.5 Bb4:.5 D5:.5 F5:1/v! E5:.5 D5:.5', 'C#5:.5! E5:.5 G5:.5 Bb5:.5 A5:.5 G5:.5 E5:1/v']
bars('theme', 2, THEME + THEME, style='o')
bars('above', 6, THIRD, style='o')
for bar, chord in enumerate(['D', 'C', 'Bb', 'A'], 2):
    ride(bar, chord, 'X............mmm' if bar < 5 else 'X.......x.x.x.x.')
for bar, chord in enumerate(['D', 'C', 'Bb', 'A'], 6):
    ride(bar, chord, GALLOP if bar < 9 else STOP)
for bar, chord in enumerate(['D', 'D', 'C', 'D', 'F', 'C', 'G', 'A'], 10):
    ride(bar, chord, STOP if bar in (13, 17) else 'x.mm m.mm x.mm m.mm' if bar % 2 else GALLOP)
for bar, chord in enumerate(['Bb', 'C', 'F', 'A'], 18):
    ride(bar, chord, 'x.m.m.m. x.m.m.m.' if bar < 20 else 'x.mmx.mm x.mmx.mm' if bar == 20 else 'X....... x.x.x.x.')
for bar, chord in enumerate(['D', 'Bb', 'F', 'C', 'D', 'Bb', 'C', 'D'], 22):
    ride(bar, chord, SONG if bar < 29 else 'X..... x. x.mm x.x.')
for bar, chord in enumerate(['D', 'Bb', 'F', 'C', 'G', 'D', 'Bb', 'B'], 34):
    ride(bar, chord, 'x.mm m.mm x.mm m.mm' if bar < 40 else 'x.x.x.x. x.x.x.x.' if bar == 40 else 'X....... x.x.x.x.')
for bar, chord in enumerate(['E', 'C', 'G', 'D2', 'E', 'C', 'D2', 'E'], 42):
    ride(bar, chord, SONG if bar < 49 else 'X..... x. x.mm x.x.')
ride(50, 'C', 'x..x..x. ........')
ride(50, 'D2', '........ x..x..x.')
ride(51, 'B', 'X............... ')
for part, notes in (('gallop', (40, 47, 52, 56, 59, 64)), ('bass', (28,))):
    S.add(part, [(208, 3.6 / S.spb, m, 1.0, 'o' if part == 'gallop' else 's') for m in notes])
S.add('soft', line('D4:.5 A4:.5 D5:.5 F5:.5 E5:.5 D5:.5 A4:1 | D4:.5 Bb4:.5 D5:.5 F5:.5 E5:.5 D5:.5 Bb4:1 |'
                   'G4:.5 Bb4:.5 D5:.5 G5:.5 F5:.5 D5:.5 Bb4:1 | A4:.5 C#5:.5 E5:.5 A5:.5 G5:.5 E5:.5 C#5:1', 120, style='o', loud=0.55))
SOLO = ['A5:1.5/b! G5:.5 F5:.5 E5:.5 D5:1/v', 'F5:.5! D5:.5 Bb4:.5 D5:.5 F5:.5 Bb5:.5 A5:.5 F5:.5',
        'C6:1.5/b! A5:.5 G5:.5 F5:.5 C5:1/v', 'G5:.25! E5:.25 C5:.25 E5:.25 G5:.25 C6:.25 G5:.25 E5:.25 D5:.5 E5:.5 G5:1/v',
        'Bb5:1/h! A5:.5 G5:.5 D5:.5 G5:.5 Bb5:.5 D6:.5', 'A5:.25! F5:.25 D5:.25 F5:.25 A5:.25 F5:.25 D5:.25 F5:.25 A5:.5 D6:1.5/v!',
        'D6:.25! C6:.25 Bb5:.25 A5:.25 C6:.25! Bb5:.25 A5:.25 G5:.25 Bb5:.25! A5:.25 G5:.25 F5:.25 A5:.25! G5:.25 F5:.25 E5:.25',
        'D#5:.5! F#5:.5 A5:.5 B5:.5 D#6:2/v!']
bars('lead', 34, SOLO, style='o', loud=0.85)
S.add('lead', line('B5:1/h! A5:.5 G5:.5 E5:2/v', 45 * 4 + 0, style='o'))
S.parts['lead'] = [x for x in S.parts['lead'] if x[0] < 168]
bars('theme', 42, ['r:4', 'r:4', 'r:4', 'r:2 F#5:.5 A5:.5 G5:.5 F#5:.5'], style='o')
S.add('theme', line('r:3 A4:.5 C5:.5', 25 * 4, style='o'))

# ---- the plant and her choir

VERSE = ['A4:1.5/ho! A4:.5/ho G4:1/ho F4:1/ho', 'F4:.5/da G4:.5/-a A4:2/-a r:1', 'G4:1.5/ho! G4:.5/ho F4:1/ho E4:1/ho', 'F4:1/ho E4:.5/-o D4:1.5/-o r:1',
         'A4:1.5/ho! A4:.5/ho C5:1/ho A4:1/ho', 'G4:1.5/ho! A4:.5/-o G4:1/-o E4:1/ho', 'Bb4:1.5/ho! A4:.5/-o G4:1/-o Bb4:1/ho', 'A4:2/ho! C#5:1/ha E5:1/ha']
RISE = ['F4:1/ha Bb4:1/-a D5:2/-a', 'G4:1/ha C5:1/-a E5:2/-a', 'A4:1/ha C5:1/-a F5:2/-a', 'E5:3/ha! A4:1/ha']
HOOK = ['D5:1.5/ha! C5:.5/-a D5:1/ha E5:1/ha', 'F5:2/ha! D5:1/-a Bb4:1/ha', 'C5:1.5/ha! Bb4:.5/-a A4:1/ha C5:1/ha', 'G4:3/ho! A4:1/ha',
        'D5:1.5/ha! C5:.5/-a D5:1/ha E5:1/ha', 'F5:1.5/ha! G5:.5/-a F5:1/-a D5:1/ha', 'E5:1.5/ha! F5:.5/-a E5:1/-a C5:1/ha', 'D5:3/ha! r:1']
UNDER = ['A4:1.5/ha A4:.5/-a A4:1/ha C5:1/ha', 'D5:2/ha Bb4:1/-a F4:1/ha', 'A4:1.5/ha G4:.5/-a F4:1/ha A4:1/ha', 'E4:3/ho E4:1/ha',
         'A4:1.5/ha A4:.5/-a A4:1/ha C5:1/ha', 'D5:1.5/ha D5:.5/-a D5:1/-a Bb4:1/ha', 'C5:1.5/ha C5:.5/-a C5:1/-a G4:1/ha', 'A4:3/ha r:1']
HIGH = HOOK[:5] + ['F5:1/ha! A5:2/ha! G5:1/-a', 'E5:1.5/ha! F5:.5/-a G5:1/-a E5:1/ha', 'D5:3/ha! r:1']
bars('voice', 10, VERSE)
bars('men', 10, VERSE, up=-12)
bars('voice', 18, RISE)
bars('men', 18, ['Bb2:4/ho', 'C3:4/ho', 'F3:4/ho', 'A2:3/ho! A2:1/ho'], up=12)
bars('voice', 22, HOOK)
bars('back', 22, UNDER)
bars('men', 22, HOOK, up=-12)
bars('voice', 30, ['D4:2/nu F4:2/-u', 'F4:1.5/nu E4:.5/-u D4:2/-u', 'G4:2/nu Bb4:2/-u', 'A4:3.5/na r:.5'], loud=0.62)
bars('back', 32, ['D4:2/nu G4:2/-u', 'E4:3.5/na r:.5'], loud=0.6)
bars('voice', 41, ['r:3 B4:1/ha!'])
bars('voice', 42, HIGH, up=2, loud=0.88)
bars('back', 42, UNDER[:5] + ['D5:1/ha F5:2/ha D5:1/-a', 'C5:1.5/ha C5:.5/-a E5:1/-a C5:1/ha', 'A4:3/ha r:1'], up=2, loud=0.85)
bars('men', 42, HOOK, up=-10, loud=0.9)
bars('voice', 50, ['G5:2/ha! A5:2/-a', 'B5:3/-a! r:1'])
bars('back', 50, ['E5:2/ha F#5:2/-a', 'F#5:3/-a r:1'])
bars('men', 50, ['C4:2/ha D4:2/-a', 'B3:3/-a r:1'])
S.add('voice', [(208, 3.2 / S.spb, 76, 1.0, 'ha')])
S.add('back', [(208, 3.2 / S.spb, m, 1.0, 'ha') for m in (68, 71)])
S.add('men', [(208, 3.2 / S.spb, m, 1.0, 'ha') for m in (52, 59)])

# ---- the beast, all four arms

S.add('drums', [(b, 'stick', 0.95) for b in (0, 2, 4, 5, 6, 7)])
S.drums('snare', 1, '............xxxX', loud=(0.3, 0.5, 0.8))
SOFT = (0.3, 0.55, 0.8)


def beat(first, last, kick, top='loose', text='X.x.X.x.X.x.X.x.', snare='....X.......X...', loud=SOFT):
    for bar in range(first, last + 1):
        S.drums('kick', bar, kick, loud=(0.4, 0.68, 0.95))
        S.drums('snare', bar, snare, loud=(0.2, 0.6, 0.97))
        S.drums(top, bar, text, loud=loud)


def tumble(bar, text):
    """A fill in sixteenths: s snare, S an accent, 1 to 4 the toms from high to low, k kick."""
    for k, c in enumerate(text.replace(' ', '')):
        piece = {'s': 'snare', 'S': 'rim', 'k': 'kick'}.get(c, 'tom' + c if c.isdigit() else None)
        if piece:
            S.add('drums', [(bar * 4 + k / 4, piece, 0.98 if c == 'S' or k % 4 == 0 else 0.78)])


for bar in (2, 3, 4):
    S.hit('crash' if bar % 2 == 0 else 'crash2', bar * 4, 0.9)
    S.drums('kick', bar, 'X...........x.x.')
    S.drums('tom4', bar, 'X.......x.x.....')
    S.drums('tom3', bar, '........x.x.....', loud=SOFT)
S.hit('crash', 20, 0.9)
S.drums('kick', 5, 'X.......X...X...')
tumble(5, '.... .... ssss 1133')
beat(6, 8, 'X.xxX.xxX.xxX.xx')
S.drums('kick', 9, 'X.xxX.xxX...X...')
S.drums('snare', 9, '....X...X...X...')
S.drums('loose', 9, 'X.x.X.x.........', loud=SOFT)
tumble(9, '.... .... .... ..ss')
beat(10, 16, 'X.xxx.xxX.xxx.xx', 'hat')
beat(17, 17, 'X.xxx.xx........', 'hat', 'X.x.X.x.........', '....X...........')
tumble(17, '.... .... S.ss 1133')
for bar in range(18, 22):
    S.drums('kick', bar, 'X...X...X...X...' if bar < 20 else 'X.x.X.x.X.x.X.x.' if bar == 20 else 'X.......X.X.X.X.')
    S.drums('tom3', bar, 'X.x.x.x.X.x.x.x.' if bar < 21 else '', loud=SOFT)
    S.drums('tom4', bar, 'X.......X.......' if bar < 21 else 'X...............')
    S.drums('snare', bar, '....x.......x...' if bar < 20 else '....x...x...x.x.' if bar == 20 else '')
tumble(21, '.... .... ssss SSSS')
for first in (22, 42):
    wild = first == 42
    beat(first, first + 7, 'xxxxxxxxxxxxxxxx' if wild else 'X.xxX.xxX.xxX.xx', 'crash2', 'X...X...X...X...', loud=(0.3, 0.45, 0.62))
    for bar in range(first, first + 8, 2):
        S.hit('crash', bar * 4, 0.95)
    S.hit('china', first * 4 + 15, 0.8)
    S.hit('china', first * 4 + 27, 0.8)
    tumble(first + 3, '.... .... .... 1133')
S.parts['drums'] = [x for x in S.parts['drums'] if not (116 <= x[0] < 120 or 196 <= x[0] < 200) or x[1] == 'crash']
tumble(29, 'k.kk S.kk k.S. S.S.')
tumble(49, 'k.kk S.kk ssss 1234')
MARCH = ['X..x..x.X..xxxx.', 'X..x..x.X.xxX.X.', 'X..x..x.X..xxxx.', 'X.xxX.xxXxxxXxxx']
for bar, text in enumerate(MARCH, 30):
    S.drums('snare', bar, text, loud=(0.2, 0.36 + 0.06 * (bar - 30), 0.66 + 0.08 * (bar - 30)))
    S.drums('kick', bar, 'X.......X.......' if bar < 33 else 'X...X...X...X...', loud=(0.3, 0.6, 0.8))
    S.drums('tom4', bar, 'X.....x.X.......' if bar < 33 else 'X.......X.......', loud=SOFT)
S.hit('crash', 120, 0.7)
tumble(33, '.... .... .... SSSS')
beat(34, 39, 'xxxxxxxxxxxxxxxx', 'bell', 'X...X...X...X...', loud=(0.4, 0.6, 0.75))
S.hit('crash', 136, 1.0)
S.hit('crash2', 144, 0.9)
S.hit('crash', 152, 0.95)
beat(40, 40, 'X.x.X.x.X.x.X.x.', 'crash2', 'X...X...X...X...', 'X...X...X...X...')
S.hit('crash', 164, 1.0)
S.hit('kick', 164, 1.0)
tumble(41, '.... 1122 3344 SSSS')
for beat_, piece in ((200, 'crash'), (200.75, 'crash2'), (201.5, 'crash'), (202, 'china'), (202.75, 'crash2'), (203.5, 'crash'), (204, 'crash')):
    S.hit(piece, beat_, 0.9)
    S.hit('kick', beat_, 1.0)
    S.hit('rim', beat_, 0.95)
tumble(51, '.... ssss 1122 3344')
S.drums('kick', 51, '....x.x.xxxxxxxx')
for piece in ('kick', 'rim', 'crash', 'crash2', 'china', 'tom4'):
    S.hit(piece, 208, 1.0)

# ---- heralds and drums of the parade

for first, up in ((22, 0), (42, 2)):
    bars('horn', first, ['D3:3 E3:1', 'F3:2 D3:2', 'C3:3 A2:1', 'G3:2 E3:2', 'D3:3 E3:1', 'F3:2 Bb3:2', 'C4:2 G3:2', 'D4:3 r:1'], up=up)
    bars('trumpet', first, ['r:2 A4:.5 A4:.5 A4:1', 'r:2 Bb4:.5 Bb4:.5 D5:1', 'r:2 A4:.5 A4:.5 C5:1', 'r:2 G4:.5 G4:.5 C5:1',
                            'r:2 A4:.5 A4:.5 A4:1', 'r:2 Bb4:.5 Bb4:.5 D5:1', 'r:2 C5:.5 C5:.5 E5:1', 'D5:1 r:.5 A4:.5 D5:1 r:1'], up=up)
    for bar, chord in enumerate([(50, 62, 65, 69), (46, 62, 65, 70), (53, 60, 65, 69), (48, 60, 64, 67)] * 2, first):
        S.add('strings', [(bar * 4, 3.9, m + up, 0.7, '') for m in chord[1:]])
for bar, chord in enumerate([(62, 65, 69), (60, 64, 67), (58, 62, 65), (57, 61, 64)], 6):
    S.add('strings', [(bar * 4, 3.9, m, 0.7, '') for m in chord])
for bar, chord in enumerate([(58, 62, 65), (60, 64, 67), (60, 65, 69), (61, 64, 69)], 18):
    S.add('strings', [(bar * 4 + k * 0.5, 0.45, m, 0.5 + 0.1 * (bar - 18), '') for k in range(8) for m in chord])
for bar, chord in enumerate([(50, 57), (46, 53), (43, 50), (45, 52)], 30):
    S.add('strings', [(bar * 4, 3.9, m, 0.45 + 0.1 * (bar - 30), '') for m in chord])
bars('horn', 50, ['C4:2 D4:2', 'B3:4'])
S.add('horn', [(208, 7.5, m, 1.0, '') for m in (52, 59, 64)])
S.add('trumpet', [(208, 7.5, m, 1.0, '') for m in (68, 71, 76)] + line('G4:.75 G4:.75 G4:.5 A4:.75 A4:.75 A4:.5 | B4:3 r:1', 200))
S.add('strings', [(208, 8, m, 0.9, '') for m in (64, 68, 71, 76)])
S.add('small', [(bar * 4 + b, 'timpani', v) for bar in (2, 3, 4) for b, v in ((0, 0.9), (2, 0.5), (2.5, 0.6))])
S.add('small', [(b, 'timpani', 1.0) for b in (20, 24, 88, 104, 120, 124, 128, 132, 168, 184, 200, 202, 204, 208)])
S.add('small', [(bar * 4 + b, 'anvil', 0.85) for bar in range(10, 17) for b in (1, 3)])
S.add('small', [(b, 'hey', 1.0) for b in (23, 27, 31, 34, 34.5, 35, 39 * 4 + 1, 39 * 4 + 3, 40 * 4 + 1, 40 * 4 + 3, 7, 87, 119, 208)])
S.add('small', [(33 * 4 - 5, 'swells', 1.0), (41 * 4 - 1.2, 'swells', 0.8), (51 * 4 - 1.2, 'swells', 0.9)])


# ---- the sound

ROOM = dict(seed=7, t60=1.1, size=1.4, bright=5500, early=0.6)


def render(stem):
    n, room = S.n, s.room(**ROOM)
    kicks = S.times('drums', 'kick')
    if stem == 'drums':
        groups = p.drum(p.rusty(kick=0.16), S.hits(), n, 21)
        # with so many kicks each one has to be short and to click
        groups['kick'] = eq(groups['kick'], ('peak', 4200, 1.0, 6))
        return with_room(glue(groups, {'kick': -1, 'snare': 5, 'toms': 1, 'hats': 3, 'metal': -1}, 0.4, 2), room, 0.15)
    if stem == 'bass':
        x, click = p.bass(p.bass_strings(), S.notes('bass', 0.95), n, 22)
        x = p.low_end(x, click, 0.5, 0.3)
        return s.pan(s.duck(x, kicks, 2.5, 0.01, 0.05), 0.0)
    if stem == 'guitar':
        left, right = p.guitar_strings(), p.guitar_strings()
        right.used = {(layer, m): 1 for layer in right.notes for m in right.notes[layer]}
        a = p.guitar(left, S.notes('gallop', 0.97), n, 23, 0.002, pick=1.2)
        b = p.guitar(right, S.notes('gallop', 0.97), n, 24, 0.003, 0.02, pick=1.2)
        both = 0.5 * (s.pan(p.amp(a, 27, 'heavy', 5), -0.85) + s.pan(p.amp(b, 26, 'heavy', 6), 0.85))
        both = s.convolve(both, s.leaning(both, s.HEAVY_CURVE, 0.8, 8))
        # the picks past the amplifiers, which flatten them
        picks = eq(s.pan(a, -0.6) + s.pan(b, 0.6), ('high', 1800), ('high', 1800), ('low', 7000))
        both += picks * db(s.loudness(both) - 9 - s.loudness(picks))
        song = p.amp(p.guitar(left, S.notes('theme', 0.98), n, 25), 30, 'lead', 7)
        third = p.amp(p.guitar(right, S.notes('above', 0.98), n, 26), 30, 'lead', 8)
        lead = p.amp(p.guitar(left, S.notes('lead', 1.0), n, 27), 33, 'lead', 7)
        soft = p.amp(p.guitar(right, S.notes('soft', 1.6), n, 28), 2, 'clean', 9)
        solo = s.pan(lead, 0.05) + 0.62 * s.pan(song, -0.3) + 0.55 * s.pan(third, 0.35)
        solo = eq(solo, ('peak', 1500, 0.7, 3), ('peak', 300, 0.8, -3))
        solo += 0.24 * s.echo(solo, 0.28125, 0.35, 4)
        out = both + 0.62 * solo + 0.5 * s.swirl(soft, 0.5, 0.002, 0.009, 0.5)
        return with_room(eq(out, ('high', 85)), room, 0.1)
    if stem == 'voice':
        lead = p.sing(S.notes('voice', 0.95), n, 26, throat=1.17, source='f4', vibrato=0.42, glide=0.06)
        many = p.choir(S.notes('voice', 0.95), n, 27, 8, 1.02, 1.26, glide=0.05)
        back = p.choir(S.notes('back', 0.95), n, 28, 6, 1.0, 1.22, glide=0.05)
        men = p.choir(S.notes('men', 0.95), n, 29, 7, 0.92, 1.06, sources=('c4', 'a3', 'd4', 'g3', 'b3'), glide=0.05)
        lead = s.press(lead, -20, 3, 0.006, 0.12)
        out = 0.75 * s.pan(lead, 0.0) + 0.85 * many + 0.6 * back + 0.8 * men
        out = eq(out, ('high', 150), ('peak', 420, 0.8, -2.5), ('peak', 3000, 0.7, 4))
        return with_room(out, s.room(10, 2.0, 2.0, 5000, 0.4, 0.028), 0.36)
    out = 1.0 * glue(p.drum(p.small(), S.hits('small'), n, 30), {}, 0)
    horn = p.Sampler('vsco/Brass/F Horn/sus/*_v[34]_*.wav', 12)
    trumpet = p.Sampler('vsco/Brass/Trumpet/sus/*_v3_*.wav', 12)
    high = p.Sampler('vsco/Strings/Violin Section/susVib/*_v2.wav', 12)
    low = p.Sampler('vsco/Strings/Cello Section/susvib/*_v3_*.wav', 12)
    out += 1.0 * horn.play(S.notes('horn', 0.95), n, 31, 0.03, 0.02, 0.15)
    out += 0.7 * eq(trumpet.play(S.notes('trumpet', 0.9), n, 32, 0.02, 0.01, 0.12), ('highshelf', 3000, 0.7, 2))
    bows = S.notes('strings', 0.97)
    out += 0.6 * high.play([x for x in bows if x[2] >= 60], n, 33, 0.05, 0.03, 0.2)
    out += 0.6 * low.play([x for x in bows if x[2] < 64], n, 34, 0.04, 0.03, 0.2)
    return with_room(out, s.room(10, 1.8, 2.0, 5000, 0.4, 0.028), 0.3)
