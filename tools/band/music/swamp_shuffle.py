"""Swamp Shuffle: a lazy blues in G that turns into a ragtime when the plant gets going. 110 beats a minute, swung.

bar  0      sticks
     1- 4   intro    the blob alone with stomps and snaps, then the imp
     5-12   verse    G7 G7 C7 G7 | G7 Eb7 D7 G7, voice and guitar answer each other
    13-20   chorus   C7 C#dim G/D E7 | A7 D7 G D7
    21-24   bridge   the blob slaps on its own, frogs
    25-28   solo     guitar over G7 C7 A7 D7
    29-36   chorus   with everybody
    37      ending   a run up in unison and one big chord
"""
import players as p
import sound as s
from song import Score, glue, line, steps, with_room
from sound import eq

SCORE = S = Score('swamp_shuffle', {'en_us': 'Swamp Shuffle', 'zh_cn': '沼泽摇摆'}, 110, 38, swing=0.33, ring=1.9, seed=11)
BALANCE = {'drums': -18.5, 'bass': -18.5, 'guitar': -20.5, 'voice': -18.8, 'extra': -25.5}
PREVIEW = 29
T = 1 / 3

S.section('intro', 0, 'bass', 0.3, ['bass', 'drums'])
S.section('intro', 3, 'guitar', 0.4, ['guitar', 'bass', 'drums'])
S.section('verse', 5, 'voice', 0.5, ['voice', 'guitar', 'bass', 'drums'])
S.section('chorus', 13, 'voice', 0.8, ['voice', 'guitar', 'drums', 'bass'])
S.section('bridge', 21, 'bass', 0.35, ['bass', 'voice', 'drums'])
S.section('solo', 25, 'guitar', 0.6, ['guitar', 'drums', 'bass'])
S.section('chorus', 29, 'voice', 1.0, ['voice', 'guitar', 'drums', 'bass'])
S.section('ending', 37, 'all', 1.0, ['voice', 'guitar', 'drums'])

# ---- the blob

G_A = 'G1:.5 r:.5 G2:.5/p F2:.5 r:.5 D2:.5 Db2:.5 C2:.5'
G_B = 'Bb1:.5 B1:.5 r:.5 D2:.5/p G1:1! F1:.5 F#1:.5'
C_A = 'C2:.5 r:.5 C3:.5/p Bb2:.5 r:.5 G2:.5 Gb2:.5 F2:.5'
VERSE = [G_A, G_B, C_A, G_B, G_A, 'Eb2:.5 r:.5 Eb3:.5/p Db3:.5 r:.5 Bb2:.5 G2:.5 Eb2:.5',
         'D2:.5 r:.5 D3:.5/p C3:.5 r:.5 A2:.5 Ab2:.5 F#2:.5', 'G1:.5 r:1 B1:.5/x G1:.5 A1:.5 Bb1:.5 B1:.5']
CHORUS = ['C2:1 E2:1/f G2:1 A2:.5/f Bb2:.5/f', 'C#2:1 E2:1/f G2:1 E2:.5/f C#2:.5/f', 'D2:1 B1:1/f G1:1 B1:1/f',
          'E2:1 G#1:1/f B1:1 D2:.5/f E2:.5/f', 'A1:1 C#2:1/f E2:1 G2:1/f', 'D2:1 F#2:1/f A2:1 C2:1/f',
          'G1:1 B1:1/f D2:1 Db2:1/f', 'G1:1 G2:.5/p F2:.5 D2:1 B1:1']
SLAP = ['G1:.5/s! G2:.5/p r:.5 G1:.5/x Bb1:.5 B1:.5 D2:.5 F2:.5/p', 'G2:1/p! F2:.5 D2:.5 Db2:.5 C2:.5 Bb1:.5 G1:.5',
        'G1:.5/s! D3:.5/p r:.5 C3:.5/p Bb2:.5 G2:.5/p F2:.5 D2:.5', 'C2:.5 C#2:.5 D2:1/s! r:2']
SOLO = ['G1:1 B1:1/f D2:1 F2:.5/f D2:.5/f', 'C2:1 E2:1/f G2:1 Bb2:.5/f G2:.5/f', 'A1:1 C#2:1/f E2:1 G2:1/f', 'D2:1 F#2:1/f A2:.5 A2:.5/p C3:.5/p D2:.5']


def bars(part, first, texts, **more):
    for k, text in enumerate(texts):
        S.add(part, line(text, (first + k) * 4, **more))


bars('bass', 1, [G_A, G_B, G_A, G_B], style='s')
bars('bass', 5, VERSE, style='s')
bars('bass', 13, CHORUS, style='s')
bars('bass', 21, SLAP, style='s', loud=0.85)
bars('bass', 25, SOLO, style='s')
bars('bass', 29, CHORUS[:7] + ['G1:1 F2:.5/p D2:.5 B1:1 G1:.5 C2:.5/f'], style='s')
S.add('bass', line('D2:t Eb2:t E2:t F2:t F#2:t r:t G1:2/s!', 148, style='s'))

# ---- the plant

LEAD = ['r:1 Bb4:.5/da C5:.5/ba Db5:.5/-a C5:.5/-a Bb4:1/ba', 'G4:2/do r:2', 'r:1 Bb4:.5/da C5:.5/ba Eb5:.5/wa C5:.5/-a Bb4:1/ba',
        'G4:1/do F4:.5/do G4:1.5/-o r:1', 'D5:1.5/wa! D5:.5/da Db5:.5/da C5:.5/-a Bb4:1/ba', 'Bb4:1/da G4:1/da Db5:1.5/wa! Bb4:.5/-a',
        'A4:1/da C5:1/da F#4:2/wo', 'G4:1.5/do r:2.5']
HOOK = ['E5:1/da! E5:.5/da D5:.5/-a C5:1/da A4:1/da', 'Bb4:2/wa! G4:1/-a r:1', 'B4:1/da! B4:.5/da A4:.5/-a G4:1/da E4:1/da', 'G#4:3/wa! r:1',
        'A4:.5/da B4:.5/da C#5:1/da E5:1/da G5:1/wa!', 'F#5:1.5/ha! E5:.5/-a D5:2/-a', 'B4:.5/da D5:.5/da E5:1/da D5:.5/da Bb4:.5/-a G4:1/do']
UNDER = ['C5:1/da C5:.5/da Bb4:.5/-a G4:1/da E4:1/da', 'G4:2/wa E4:1/-a r:1', 'G4:1/da G4:.5/da F#4:.5/-a D4:1/da B3:1/da', 'E4:3/wa r:1',
         'E4:.5/da G4:.5/da A4:1/da C#5:1/da E5:1/wa', 'C5:1.5/ha A4:.5/-a F#4:2/-a', 'G4:.5/da B4:.5/da B4:1/da G4:.5/da F4:.5/-a D4:1/do']
bars('voice', 5, LEAD)
bars('voice', 13, HOOK)
S.add('back', line('r:1 F#4:1/wa C4:1/wa r:1', 20 * 4))
S.add('voice', line('r:1 C5:1/wa A4:1/wa r:1', 20 * 4))
S.add('voice', line('r:3 D5:1/wu', 22 * 4))
S.add('voice', line('r:2 Db5:.5/wa! C5:1.5/-a', 24 * 4))
bars('voice', 29, HOOK + ['B4:.5/da D5:.5/da E5:1/da! G5:2/wa!'])
bars('back', 29, UNDER + ['G4:.5/da B4:.5/da B4:1/da D5:2/wa'])
S.add('voice', line('D5:t/da Eb5:t/da E5:t/da F5:t/da F#5:t/da r:t G5:2/wa!', 148))
S.add('back', line('D4:t/da Eb4:t/da E4:t/da F4:t/da F#4:t/da r:t B4:2/wa!', 148))
S.add('back', line('r:2 D5:2/wa', 148))

# ---- the imp

SHAPE = {'G7': (53, 59, 62), 'C7': (52, 58, 62), 'Eb7': (55, 61, 63), 'D7': (54, 60, 65), 'Cd': (52, 58, 61), 'G': (55, 59, 62),
         'E7': (56, 62, 64), 'A7': (55, 61, 64), 'D9': (54, 60, 64), 'G6': (55, 59, 64)}


def strum(bar, chord, text, long=0.3, each=0.5):
    for beat, hard in steps(text, bar * 4, each):
        for midi in SHAPE[chord]:
            S.add('chords', [(beat, long, midi, hard, 'o')])


for bar, chord in enumerate(['G7', 'G7', 'C7', 'G7', 'G7', 'Eb7', 'D7', 'G7'], 5):
    strum(bar, chord, '..x...x.')
strum(3, 'G7', 'x.......', 3.4)
RAG = ['C7', 'Cd', 'G', 'E7', 'A7', 'D9', 'G6', 'D7']
for first in (13, 29):
    for bar, chord in enumerate(RAG if first == 13 else RAG[:7] + ['G6'], first):
        strum(bar, chord, 'x.Xox.X.' if bar % 2 else 'x.X.x.Xo', 0.42)
for bar, chord in enumerate(['G7', 'C7', 'A7', 'D7'], 25):
    strum(bar, chord, '..x...x.')
S.add('riff', line('r:2 F4:.5/s G4:.5/o Bb4:1/v | Db5:.5/h! C5:.5 Bb4:.5 G4:.5 F4:.5 G4:1.5/v', 12, style='o'))
S.add('riff', line('r:2 r:.5 G4:.5/o Bb4:.5/h G4:.5/v', 6 * 4, style='o'))
S.add('riff', line('r:2.5 Bb4:.5/h! G4:.5 F4:.5', 8 * 4, style='o'))
S.add('riff', line('r:1.5 F5:.5/h! D5:.5 Db5:.5 C5:.5 Bb4:.5', 12 * 4, style='o'))
S.add('riff', line('r:1 Bb4:.5/h G4:.5 r:1 E4:.5 G4:.5', 14 * 4, style='o'))
S.add('riff', line('r:3 E4:.5 G#4:.5', 16 * 4, style='o'))
S.add('riff', line('r:2 r:.5 D5:.5/s! C5:.5 B4:.5', 20 * 4, style='o'))
S.add('riff', line('r:3 Bb4:.5/h G4:.5', 30 * 4, style='o'))
S.add('riff', line('r:3 E4:.5 G#4:.5', 32 * 4, style='o'))
S.add('lead', line('Bb4:.5/h B4:.5 D5:1/v! G5:.5/h F5:.5 D5:1/v | E5:.5/h G5:.5 Bb5:1/v! A5:.5 G5:.5 E5:1/v |'
                   'A5:1/b! G5:t E5:t C#5:t E5:.5 G5:.5 A5:1/v | F#5:t! A5:t C6:t A5:t F#5:t D5:t C#5:.5/h D5:.5 D5:1/v!', 25 * 4, style='o', loud=0.85))
S.add('riff', line('D4:t Eb4:t E4:t F4:t F#4:t r:t r:2', 148, style='o', loud=0.95))
S.add('chords', [(150, 3.4, m, 1.0, 'o') for m in (43, 50, 55, 59, 64, 69)])

# ---- the beast

TRIP = dict(each=T)
S.add('drums', [(b, 'stick', 0.95) for b in (0, 1, 2, 3)])
for bar in range(1, 5):
    S.drums('kick', bar, 'X.....X.....', **TRIP)
    if bar > 2:
        S.drums('hat', bar, 'x.xx.xx.xx.x', loud=(0.3, 0.5, 0.8), **TRIP)
        S.drums('stick', bar, '...x.....x..', **TRIP)
S.drums('tom1', 4, '......X..x..', **TRIP)
S.drums('tom3', 4, '........x.xX', **TRIP)
for bar in range(5, 13):
    S.drums('hat', bar, 'X.xx.xX.xx.x', loud=(0.3, 0.45, 0.7), **TRIP)
    S.drums('kick', bar, ('X....xX.....', 'X.....X..x.x')[bar % 2], **TRIP)
    S.drums('stick', bar, '...X.....X..', **TRIP)
    S.drums('snare', bar, '.....o.....o' if bar % 2 else '........o...', loud=(0.16, 0.5, 0.9), **TRIP)
    S.drums('half', bar, '...........x' if bar in (6, 8, 10) else '', **TRIP)
S.parts['drums'] = [x for x in S.parts['drums'] if not (x[0] >= 50 and x[0] < 52 and x[1] in ('stick', 'hat'))]
S.drums('snare', 12, '......xxxXxX', loud=(0.3, 0.6, 0.95), **TRIP)
S.drums('tom3', 12, '..........x.', **TRIP)
for first in (13, 29):
    for bar in range(first, first + 8):
        S.drums('ride', bar, 'X..x.xX..x.x', loud=(0.4, 0.6, 0.8), **TRIP)
        S.drums('chik', bar, '...x.....x..', loud=(0.4, 0.5, 0.8), **TRIP)
        S.drums('kick', bar, ('X....xX....x', 'X..x..X....x')[bar % 2], loud=(0.4, 0.62, 0.95), **TRIP)
        S.drums('snare', bar, '...X.o.o.X.o' if bar % 2 else '..oX.....X.o', loud=(0.2, 0.5, 0.92), **TRIP)
    S.hit('crash', first * 4, 0.9)
    S.hit('crash', first * 4 + 16, 0.75)
    S.drums('rim', first + 1, '...........X', **TRIP)
    S.drums('tom1', first + 3, '......xxx...', loud=(0.4, 0.7, 0.9), **TRIP)
    S.drums('tom3', first + 3, '.........xxX', loud=(0.4, 0.7, 0.9), **TRIP)
S.drums('snare', 20, '......xxx...', **TRIP)
S.drums('tom3', 20, '.........X.X', **TRIP)
for bar in range(21, 24):
    S.drums('kick', bar, 'X.....X.....', **TRIP)
    S.drums('stick', bar, '...x.....x..' if bar != 22 else '...x.x...x.x', **TRIP)
    S.drums('hat', bar, '.....o.....o', loud=(0.4, 0.5, 0.8), **TRIP)
S.drums('kick', 24, 'X.xX........', **TRIP)
S.drums('snare', 24, '...X........', **TRIP)
S.drums('tom1', 24, '.........xx.', **TRIP)
S.drums('snare', 24, '...........X', **TRIP)
for bar in range(25, 29):
    S.drums('half', bar, 'X..x..X..x..', loud=(0.4, 0.55, 0.75), **TRIP)
    S.drums('hat', bar, '..x..x..x..x', loud=(0.3, 0.5, 0.8), **TRIP)
    S.drums('kick', bar, ('X....xX....x', 'X..x..X..x.x')[bar % 2], **TRIP)
    S.drums('snare', bar, '...X.o...X.o' if bar < 28 else '...X........', loud=(0.2, 0.5, 0.95), **TRIP)
S.hit('crash', 100, 0.85)
S.hit('crash2', 108, 0.6)
S.drums('snare', 28, '......XxxXxx', **TRIP)
S.drums('tom3', 28, '.......x..xX', **TRIP)
S.drums('crash2', 35, 'X...........', **TRIP)
S.drums('crash2', 36, '......X.....', **TRIP)
S.drums('snare', 37, 'xxxxX.......', loud=(0.4, 0.75, 1), **TRIP)
S.drums('kick', 37, 'x.x.X.X.....', **TRIP)
S.drums('rim', 37, '......X.....', **TRIP)
S.hit('crash', 150, 1.0)
S.hit('crash2', 150, 1.0)

# ---- hands that are free

for bar in range(1, 13):
    S.add('small', [(bar * 4 + b, 'snap', 0.8) for b in (1, 3)])
for bar in range(21, 24):
    S.add('small', [(bar * 4 + b, 'snap', 0.9) for b in (1, 3)])
S.add('small', [(bar * 4 + b, 'stomp', 0.9) for bar in (1, 2) for b in (0, 2)])
S.add('small', [(bar * 4 + b, 'clap', 0.8) for bar in range(29, 37) for b in (1, 3)])
S.add('small', [(bar * 4 + b * T, 'tambourine', 0.5 + 0.3 * (b % 6 == 3)) for bar in range(29, 37) for b in (0, 2, 3, 5, 6, 8, 9, 11)])
S.add('small', [(9.5, 'frog', 0.7), (22 * 4 - 1.5, 'frog', 0.8), (22 * 4 + 1.5, 'frogs', 0.8), (23 * 4 + 1.5, 'frog', 0.9),
                (23 * 4 + 3.5, 'frogs', 0.8), (24 * 4 + 1, 'vibraslap', 0.9), (13 * 4 - 3.5, 'frogs', 0.6)])
ORGAN = {'C7': (60, 64, 70), 'Cd': (61, 64, 70), 'G': (62, 67, 71), 'E7': (62, 68, 71), 'A7': (61, 67, 69), 'D9': (60, 66, 69), 'G6': (62, 64, 67),
         'D7': (60, 66, 69)}
for first in (13, 29):
    for bar, chord in enumerate(RAG, first):
        for m in ORGAN[chord]:
            S.add('organ', [(bar * 4, 1.8, m, 0.6, ''), (bar * 4 + 2, 1.4, m, 0.7, '')])
for bar, chord in enumerate(['G', 'C7', 'A7', 'D9'], 25):
    for m in ORGAN[chord]:
        S.add('organ', [(bar * 4 + 0.5, 0.4, m, 0.6, ''), (bar * 4 + 2.5, 0.4, m, 0.7, '')])
S.add('organ', [(150, 3.4, m, 0.8, '') for m in (62, 67, 71, 76)])
S.add('harp', line('r:2 D5:2/ | Db5:.5 C5:.5 Bb4:1 G4:2', 12))
S.add('harp', line('r:2 Bb4:.5 Db5:.5 C5:1', 10 * 4))
S.add('harp', line('r:1.5 D5:.5 F5:1 G5:1', 24 * 4))
for first in (13, 29):
    S.add('tuba', [(bar * 4 + b, 0.7, m, 0.8, '') for bar, pair in enumerate(
        ((36, 43), (37, 43), (38, 43), (40, 35), (33, 40), (38, 33), (31, 38), (31, 38)), first) for b, m in ((0, pair[0]), (2, pair[1]))])
S.add('tuba', [(150, 3.0, 31, 1.0, '')])


# ---- the sound

ROOM = dict(seed=5, t60=0.55, size=0.8, bright=5200, early=0.9)


def render(stem):
    n, room = S.n, s.room(**ROOM)
    if stem == 'drums':
        groups = p.drum(p.jazz(), S.hits(), n, 21)
        return with_room(glue(groups, {'kick': 3, 'snare': 1, 'toms': 0, 'hats': 1, 'metal': -1}, 0.3), room, 0.16)
    if stem == 'bass':
        x, click = p.bass(p.bass_strings(), S.notes('bass', 0.93), n, 22)
        x = p.low_end(x + 0.3 * p.wah(x, 240, 1900, 3.0), click, 0.2, 0.4)
        return with_room(s.pan(x, 0.0), room, 0.04)
    if stem == 'guitar':
        strings = p.guitar_strings()
        t = s.clock(n / s.SR)
        shake = 1 - 0.28 * (0.5 + 0.5 * s.np.sin(s.TAU * 5.4 * t))
        chords = p.amp(p.guitar(strings, S.notes('chords'), n, 23), 7, 'clean', 1) * shake
        fills = p.amp(p.guitar(strings, S.notes('riff', 0.96), n, 24), 15, 'crunch', 2)
        lead = p.amp(p.guitar(strings, S.notes('lead', 0.98), n, 25), 19, 'crunch', 2)
        out = s.pan(chords, 0.38) * 0.75 + s.pan(fills, 0.24) * 0.62 + s.pan(lead, 0.1) * 0.8
        out = eq(out, ('high', 110), ('peak', 380, 0.8, -2))
        out += 0.22 * s.echo(s.pan(lead + fills, 0.0), 0.115, 0.3, 2)
        return with_room(out, room, 0.2)
    if stem == 'voice':
        lead = p.sing(S.notes('voice', 0.96), n, 26, throat=1.16, source='f4', vibrato=0.45, glide=0.085)
        double = p.sing(S.notes('voice', 0.96), n, 27, throat=1.22, source='e4', vibrato=0.35, glide=0.1, detune=0.07, spread=0.006)
        back = p.choir(S.notes('back', 0.95), n, 28, 4, 1.02, 1.22)
        lead = s.press(lead, -20, 3, 0.006, 0.12)
        out = s.pan(lead, 0.0) + 0.28 * s.pan(double, -0.35) + 0.62 * back
        out = eq(out, ('peak', 420, 0.9, -2), ('peak', 3000, 0.8, 2.5))
        return with_room(out + 0.14 * s.echo(out, 0.278, 0.3, 3), s.room(8, 1.1, 1.3, 5200, 0.5, 0.018), 0.24)
    font = p.Font()
    out = glue(p.drum(p.small(), S.hits('small'), n, 29), {}, 0) * 1.0
    organ = font.play(16, S.notes('organ', 0.9), n, 30, 0.06)
    out += 0.22 * s.swirl(eq(organ, ('high', 180), ('low', 5000)), 5.6, 0.0006, 0.004, 0.5)
    harp = p.Sampler('vcsl/Aerophones/Free Aerophones/Harmonica-Hohner-Super64/Sustains/Vib/*.wav', 12)
    out += 0.55 * eq(harp.play(S.notes('harp', 0.95), n, 31, 0.01, 0.02, 0.1), ('high', 300), ('peak', 1800, 0.8, 3))
    out += 0.35 * eq(font.play(58, S.notes('tuba'), n, 32, 0.08), ('high', 45), ('low', 1400))
    return with_room(out, room, 0.25)
