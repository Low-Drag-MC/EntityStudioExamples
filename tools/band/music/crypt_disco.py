"""Crypt Disco: skeleton funk in A minor over a kick on every beat. 124 beats a minute, straight.

bar  0      sticks
     1- 8   intro    an old organ over the kick, then the bass in octaves, then the imp's riff
     9-16   verse    over a bass that creeps down: Am Am/G# Am/G D/F# | F Bm7b5 E7 E7
    17-24   chorus   Am F Dm E7 | Am F Bb E7
    25-28   solo     the blob alone with kick and claps
    29-32   bridge   diminished chords climb over a pedal, a snare rolls up, one beat of nothing
    33-40   chorus   with strings and a second voice
    41-42   ending   the riff in unison, a hit that rings
"""
import numpy as np

import players as p
import sound as s
from song import Score, glue, line, steps, with_room
from sound import eq

SCORE = S = Score('crypt_disco', {'en_us': 'Crypt Disco', 'zh_cn': '墓穴迪斯科'}, 124, 42, swing=0.0, ring=3.0, seed=12)
BALANCE = {'drums': -18.0, 'bass': -18.0, 'guitar': -21.5, 'voice': -18.4, 'extra': -23.5}
PREVIEW = 33

S.section('intro', 0, 'drums', 0.35, ['drums'])
S.section('intro', 3, 'bass', 0.45, ['bass', 'drums'])
S.section('intro', 5, 'guitar', 0.55, ['guitar', 'drums'])
S.section('verse', 9, 'voice', 0.6, ['voice', 'bass'])
S.section('chorus', 17, 'voice', 0.85, ['voice', 'guitar', 'drums'])
S.section('solo', 25, 'bass', 0.6, ['bass', 'drums'])
S.section('bridge', 29, 'voice', 0.45, ['voice', 'drums'])
S.section('chorus', 33, 'voice', 1.0, ['voice', 'guitar', 'drums'])
S.section('ending', 41, 'all', 1.0, ['guitar', 'voice', 'drums'])


def bars(part, first, texts, **more):
    for k, text in enumerate(texts):
        S.add(part, line(text, (first + k) * 4, **more))


# ---- the blob: low on the beat, the octave behind it

def octaves(low, last=''):
    """A bar of octaves on `low` (a name like A1); `last` replaces its last beat."""
    high = low[:-1] + str(int(low[-1]) + 1)
    beat = f'{low}:.5/s {high}:.5/p '
    pushed = f'{low}:.5/s {high}:.25/p {low}:.25/x '
    return beat + pushed + beat + (last or pushed)


GROOVE = [octaves('A1'), octaves('A1', 'A1:.5/s C2:.25/s D2:.25/p '), octaves('F1'), octaves('E1', 'E2:.5/p G#1:.5/s ')]
CREEP = [octaves('A1'), octaves('G#1'), octaves('G1'), octaves('F#1', 'F#2:.5/p F#1:.5/s '), octaves('F1'), octaves('B1', 'D2:.5/p B1:.5/s '),
         octaves('E1'), octaves('E1', 'E2:.5/p G#1:.25/s B1:.25/s ')]
CHORUS = [octaves('A1', 'G1:.5/s G2:.5/p '), octaves('F1', 'F1:.5/s F2:.25/p E2:.25/p '), octaves('D2', 'D2:.5/s E2:.25/s F2:.25/p '),
          octaves('E1', 'E2:.5/p G#1:.5/s '), octaves('A1', 'G1:.5/s G2:.5/p '), octaves('F1', 'F1:.5/s A1:.5/p '), octaves('Bb1'),
          octaves('E1', 'E2:.5/p G#1:.5/s ')]
SOLO = ['A1:.5/s! A2:.25/p A1:.25/x C2:.25 D2:.25 A2:.5/p! G2:.5/p E2:.5 G2:.25/p A2:.25/p r:.5',
        'A1:.5/s! A2:.25/p A1:.25/x Eb2:.5/s! D2:.5 C2:.5 A1:.5 G1:.5 G#1:.5',
        'A1:.5/s! A2:.25/p A1:.25/x C3:.5/p! B2:.25/p A2:.25/p G2:.5/p E2:.25 G2:.25/p A2:.5/p E2:.5',
        'F2:1/g! E2:1/g E1:.5/s! E2:.25/p E1:.25/x G#1:.5 B1:.5']
bars('bass', 3, GROOVE[:2] + GROOVE, style='s')
bars('bass', 9, CREEP, style='s')
bars('bass', 17, CHORUS, style='s')
bars('bass', 25, SOLO, style='s', loud=0.85)
for bar in range(29, 32):
    S.add('bass', [(bar * 4 + k * 0.5, 0.42, 28, 0.5 + 0.1 * (bar - 29) + 0.05 * (k % 2 == 0), 'f') for k in range(8)])
bars('bass', 32, ['E1:.5/f E1:.5/f E1:.5/f E1:.5/f G#1:.5/s B1:.5/s r:1'])
bars('bass', 33, CHORUS, style='s')
RIFF_END = '{0}:.75 {0}:.75 {1}:.5 r:.5 {2}:.5 {3}:.5 {4}:.5'
bars('bass', 41, [RIFF_END.format('A1', 'C2', 'Bb1', 'A1', 'G#1')], style='s', loud=0.95)
S.add('bass', [(168, 3.4, 33, 1.0, 's')])

# ---- the plant

LEAD = ['r:.5 A4:.5/da C5:.5/da A4:.5/da E5:1/da! r:1', 'r:.5 B4:.5/da D5:.5/da B4:.5/da E5:1/da! r:1',
        'r:.5 C5:.5/da E5:.5/da C5:.5/da G5:1/ha! E5:1/-a', 'D5:1.5/wa C5:.5/-a A4:1/da r:1',
        'r:.5 A4:.5/da C5:.5/da A4:.5/da F5:1/da! r:1', 'r:.5 B4:.5/da D5:.5/da B4:.5/da F5:1/ha! D5:1/-a',
        'E5:1.5/wa! F5:.5/-a E5:1/-a D5:1/-a', 'B4:1/da G#4:1/da E5:1.5/wa! r:.5']
HOOK = ['E5:1.5/da! D5:.5/da C5:.5/da D5:.5/da E5:1/wa', 'C5:1.5/da A4:.5/-a r:1 A4:.5/da C5:.5/da',
        'D5:1.5/da! E5:.5/da F5:1/wa E5:.5/-a D5:.5/-a', 'E5:2/ha! B4:1/-a G#4:1/da',
        'E5:1.5/da! D5:.5/da C5:.5/da D5:.5/da E5:1/wa', 'F5:1.5/ha! E5:.5/da D5:.5/da C5:.5/da A4:1/da',
        'D5:1/da F5:1/wa! E5:.5/da D5:.5/da Bb4:1/da', 'B4:.5/da C5:.5/da D5:.5/da B4:.5/da G#4:1/da E5:1/ha']
TOP = HOOK[:4] + ['E5:1/da A5:1.5/ha! G5:.5/-a E5:1/da', 'F5:1.5/ha! E5:.5/da D5:.5/da C5:.5/da A4:1/da',
                  'D5:1/da F5:1/wa! A5:1/ha! F5:1/-a', 'E5:1.5/ha! D5:.5/da B4:.5/da D5:.5/da G#4:1/da']
SECOND = ['C5:1.5/da B4:.5/da A4:.5/da B4:.5/da C5:1/wa', 'A4:1.5/da F4:.5/-a r:1 F4:.5/da A4:.5/da',
          'A4:1.5/da C5:.5/da D5:1/wa C5:.5/-a A4:.5/-a', 'B4:2/ha G#4:1/-a E4:1/da', 'C5:1/da E5:1.5/ha D5:.5/-a C5:1/da',
          'A4:1.5/ha C5:.5/da A4:.5/da A4:.5/da F4:1/da', 'Bb4:1/da D5:1/wa F5:1/ha D5:1/-a', 'B4:1.5/ha B4:.5/da G#4:.5/da B4:.5/da E4:1/da']
bars('voice', 9, LEAD)
bars('voice', 17, HOOK)
bars('voice', 27, ['r:3 A4:.5/wu C5:.5/wu', 'D5:.5/wu C5:1.5/-u r:2'])
bars('voice', 29, ['G#4:4/hu', 'B4:4/-u', 'D5:4/-o', 'F5:2/-a E5:1/-a r:1'], loud=0.75)
bars('voice', 33, TOP)
bars('back', 33, SECOND)
bars('back', 29, ['E4:4/hu', 'G#4:4/-u', 'B4:4/-o', 'D5:2/-a B4:1/-a r:1'], loud=0.7)
# others answer from the vault behind
for first in (17, 33):
    S.add('back', line('r:2 E5:.5/hu? r:.5 E5:.5/hu? r:.5', (first + 1) * 4))
    S.add('back', line('r:2 C5:.5/hu? r:.5 C5:.5/hu? r:.5', (first + 1) * 4))
S.add('voice', [(168, 3.0, 76, 1.0, 'ha')])
S.add('voice', line('A4:.75/da! A4:.75/da C5:.5/da r:.5 Bb4:.5/da A4:.5/da G#4:.5/da', 164))
S.add('back', [(168, 3.0, m, 0.95, 'ha') for m in (60, 64, 69, 72)])

# ---- the imp

TRIAD = {'Am': (64, 67, 72), 'F': (65, 69, 72), 'Dm': (65, 69, 74), 'E7': (64, 68, 74), 'Bb': (65, 70, 74), 'Bo': (65, 69, 74), 'D': (66, 69, 74),
         'Ab': (64, 68, 72), 'C': (64, 67, 72)}


def chop(bar, chord, text, part='chords', long=0.16):
    for beat, hard in steps(text, bar * 4):
        style = 'x' if hard < 0.5 else 'o'
        for midi in TRIAD[chord]:
            S.add(part, [(beat, long if hard < 0.9 else 0.32, midi, max(hard, 0.5), style)])


RIFF = ['A4:.5/o! r:.25 A4:.25 C5:.5 A4:.5 G#4:.5 A4:.5 E4:1/v', 'F4:.5/o! r:.25 F4:.25 A4:.5 F4:.5 E4:1/v G#4:.5 B4:.5']
bars('riff', 5, RIFF + RIFF, style='o', loud=0.85)
for bar, chord in enumerate(['Am', 'Ab', 'Am', 'D', 'F', 'Bo', 'E7', 'E7'], 9):
    chop(bar, chord, 'o.xo..X.o.xo..xo')
for first in (17, 33):
    for bar, chord in enumerate(['Am', 'F', 'Dm', 'E7', 'Am', 'F', 'Bb', 'E7'], first):
        chop(bar, chord, 'o.X.oox.o.X.oox.' if bar % 2 else 'o.X.oox.oxX.o.xx')
S.add('riff', line('r:2 E5:.5/s! D5:.25 C5:.25 A4:.5 r:.5', 18 * 4, style='o'))
S.add('riff', line('r:2.5 E5:.25/s D5:.25 B4:.5 G#4:.5', 20 * 4, style='o'))
S.add('riff', line('r:2 E5:.5/s! D5:.25 C5:.25 A4:.5 r:.5', 34 * 4, style='o'))
S.add('riff', line('r:2.5 E5:.25/s D5:.25 B4:.5 G#4:.5', 36 * 4, style='o'))
S.add('riff', line('r:2 E5:.25/s! F5:.25 G#5:.25 B5:.25 A5:1/v!', 24 * 4, style='o'))
bars('riff', 41, ['A4:.75/o! A4:.75 C5:.5 r:.5 Bb4:.5 A4:.5 G#4:.5'], style='o', loud=0.95)
S.add('chords', [(168, 3.5, m, 1.0, 'o') for m in (45, 52, 57, 60, 64, 71)])

# ---- the beast

S.add('drums', [(b, 'stick', 0.95) for b in (0, 1, 2, 3)])
FOUR, BACK, PEA = 'X...X...X...X...', '....X.......X...', 'x.X.x.X.x.X.x.X.'
QUIET = (0.3, 0.5, 0.75)


def floor(first, last, hats=True, snare=True, ghosts=True):
    for bar in range(first, last + 1):
        S.drums('kick', bar, FOUR)
        if snare:
            S.drums('snare', bar, BACK if not ghosts or bar % 2 else '....X..o.o..X..o', loud=(0.18, 0.5, 0.92))
        if hats:
            S.drums('hat', bar, 'xo..xo..xo..xo..', loud=QUIET)
            S.drums('open' if hats == 2 else 'half', bar, '..x...x...x...x.', loud=(0.4, 0.62, 0.8))
            if bar % 4 == 0:
                S.drums('hat', bar, '...........x...x', loud=QUIET)


for bar in (1, 2):
    S.drums('kick', bar, FOUR)
    S.drums('hat', bar, '..x...x...x...xx', loud=QUIET)
for bar in (3, 4):
    S.drums('kick', bar, FOUR)
    S.drums('hat', bar, 'x.x.x.x.x.x.x.xx', loud=QUIET)
    S.drums('stick', bar, BACK)
S.drums('snare', 4, '............x.xX')
floor(5, 8, 1)
floor(9, 16, 1)
floor(17, 24, 2)
for bar in range(25, 29):
    S.drums('kick', bar, FOUR if bar < 28 else 'X...X...X...X.X.')
    S.drums('hat', bar, '..x...x...x...x.', loud=QUIET)
for bar, text in enumerate(['x...x...x...x...', 'x.x.x.x.x.x.x.x.', 'x.x.x.x.xxxxxxxx', 'xxxxxxxxxxx.....'], 29):
    loud = 0.24 + 0.17 * (bar - 29)
    S.add('drums', [(beat, 'snare', min(0.95, loud + 0.012 * k)) for k, (beat, _) in enumerate(steps(text, bar * 4))])
    S.drums('kick', bar, 'X.......X.......' if bar < 31 else FOUR if bar == 31 else 'X...X...X.......')
floor(33, 40, 2)
S.drums('snare', 8, '........x.x.xXxX')
S.drums('tom1', 8, '..........xx....')
S.drums('tom3', 8, '..............x.')
S.drums('snare', 16, '..........x.xxXX')
S.drums('tom1', 16, '........xx......')
S.drums('snare', 20, '..............xx')
S.drums('tom1', 24, '........xx......')
S.drums('tom2', 24, '..........xx....')
S.drums('tom3', 24, '............xx..')
S.drums('tom4', 24, '..............XX')
S.drums('snare', 36, '..............xx')
S.drums('snare', 40, '........x.xxxxXX')
S.drums('tom1', 40, '........xx......')
S.drums('tom3', 40, '............xxx.')
for bar in (5, 9, 17, 25, 33, 37):
    S.hit('crash', bar * 4, 0.9 if bar in (17, 33) else 0.7)
S.hit('crash2', 21 * 4, 0.6)
S.hit('crash2', 33 * 4, 0.8)
S.drums('kick', 41, 'X..X..X...X.X.X.')
S.drums('snare', 41, 'X..X..X...x.x.X.')
S.hit('crash', 164, 0.8)
S.hit('crash2', 165.5, 0.7)
S.hit('kick', 168, 1.0)
S.hit('rim', 168, 1.0)
S.hit('crash', 168, 1.0)
S.hit('china', 168, 0.8)

# ---- the old instruments of the crypt, and hands

CHORDS = {'Am': (57, 60, 64, 69), 'Bb': (58, 62, 65, 70), 'E7': (56, 59, 62, 64), 'F': (57, 60, 65, 69), 'Dm': (57, 62, 65, 69), 'Go': (56, 59, 62, 65),
          'Bo': (59, 62, 65, 68), 'Do': (62, 65, 68, 71), 'Fo': (65, 68, 71, 74)}
for bar, words in enumerate(['Am:0:1.5 Am:1.75:.25 Am:2:1 Bb:3:1', 'E7:0:2 E7:2.5:.5 Go:3:1', 'Am:0:1.5 Am:1.75:.25 Am:2:1 Bb:3:1', 'E7:0:2 E7:2.5:.5 Go:3:1'], 1):
    for word in words.split():
        chord, at, long = word.split(':')
        S.add('organ', [(bar * 4 + float(at), float(long) * 0.92, m, 0.8, '') for m in CHORDS[chord]])
S.add('organ', [(4, 7.8, 33, 0.7, ''), (12, 7.8, 33, 0.5, '')])
for bar, chord in enumerate(['Go', 'Bo', 'Do', 'Fo'], 29):
    S.add('organ', [(bar * 4, 3.9 if bar < 32 else 2.9, m, 0.55 + 0.12 * (bar - 29), '') for m in CHORDS[chord]])
S.add('organ', [(168, 3.4, m, 1.0, '') for m in (33, 45, 57, 60, 64, 69, 71)])
CLAV = 'x..xo.x.x.oxo.x.'
for first, chords in ((9, ['Am', 'E7', 'Am', 'Dm', 'F', 'Bo', 'E7', 'E7']), (17, ['Am', 'F', 'Dm', 'E7', 'Am', 'F', 'Bb', 'E7']),
                      (33, ['Am', 'F', 'Dm', 'E7', 'Am', 'F', 'Bb', 'E7'])):
    for bar, chord in enumerate(chords, first):
        for k, (beat, hard) in enumerate(steps(CLAV, bar * 4)):
            notes = CHORDS[chord]
            S.add('clav', [(beat, 0.2, notes[(0, 2, 1, 3, 2, 1, 0, 3)[k % 8]] - 12 * (k % 3 == 0), hard, '')])
STRINGS = ['A5:2 G5:1 E5:1', 'F5:3 r:1', 'F5:.25 G5:.25 A5:.25 B5:.25 C6:1 A5:2', 'B5:2 G#5:1 E5:.5 G#5:.5', 'A5:1 C6:1 B5:1 G5:1',
           'A5:2 F5:.25 G5:.25 A5:.25 B5:.25 C6:1', 'D6:2 Bb5:1 F5:1', 'E5:.25 F5:.25 G#5:.25 A5:.25 B5:.25 C6:.25 D6:.25 E6:.25 D6:1 B5:1']
bars('strings', 33, STRINGS)
bars('strings', 17, ['r:4', 'r:2 C5:.25 D5:.25 E5:.25 F5:.25 A5:1', 'r:4', 'r:2 E5:.25 F5:.25 G#5:.25 B5:.25 D6:1',
                     'r:4', 'r:2 C5:.25 D5:.25 E5:.25 F5:.25 A5:1', 'D5:2 F5:2', 'E5:2 G#5:1 B5:1'])
S.add('strings', [(168, 3.0, m, 0.9, '') for m in (69, 76, 81)])
for first, last in ((5, 8), (17, 24), (25, 28), (33, 40)):
    S.add('small', [(bar * 4 + b, 'clap', 0.9) for bar in range(first, last + 1) for b in (1, 3)])
S.add('small', [(bar * 4 + b * 0.25, 'tambourine', 0.45 + 0.35 * (b % 4 == 2)) for bar in range(33, 41) for b in range(0, 16) if b % 4 != 1])
S.add('small', [(bar * 4 + b * 0.25, 'shaker', 0.4 + 0.4 * (b % 4 == 2)) for bar in range(9, 17) for b in range(0, 16) if b % 4 != 1])
S.add('small', [(12, 'vibraslap', 0.8), (26 * 4 + 3, 'vibraslap', 0.9), (28 * 4 + 3, 'cowbell', 0.6), (28 * 4 + 3.5, 'cowbell', 0.7), (33 * 4 - 8, 'swell', 1.0),
                (3 * 4 + 3, 'flexatone', 0.6), (16 * 4 + 2, 'flexatone', 0.5)])


# ---- the sound

ROOM = dict(seed=6, t60=0.7, size=1.0, bright=6000, early=0.7)


def render(stem):
    n, room = S.n, s.room(**ROOM)
    kicks = S.times('drums', 'kick')
    if stem == 'drums':
        groups = p.drum(p.rusty(dry=True, kick=0.3), S.hits(), n, 21)
        # the half open hat of this kit whistles
        groups['hats'] = eq(groups['hats'], ('peak', 1308, 9, -16), ('high', 700))
        return with_room(glue(groups, {'kick': 0, 'snare': 2, 'toms': 0, 'hats': 1, 'metal': 0}, 0.35, 0), room, 0.12)
    if stem == 'bass':
        x, click = p.bass(p.bass_strings(), S.notes('bass', 0.86), n, 22)
        x = p.low_end(x + 0.35 * p.wah(x, 260, 2600, 3.6, 0.004, 0.11), click, 0.25, 0.5)
        return s.pan(s.duck(x, kicks, 3.5, 0.015, 0.09), 0.0)
    if stem == 'guitar':
        strings = p.guitar_strings()
        chords = p.amp(p.guitar(strings, S.notes('chords'), n, 23), 5, 'clean', 3)
        chords = s.press(eq(chords, ('high', 260), ('peak', 2600, 0.8, 4)), -16, 4, 0.004, 0.08)
        riff = p.amp(p.guitar(strings, S.notes('riff', 0.9), n, 24), 14, 'crunch', 4)
        out = 0.7 * s.swirl(chords, 0.55, 0.0016, 0.007, 0.4) * np.array([0.65, 1.15]) + 0.75 * s.pan(riff, -0.25)
        out += 0.2 * s.echo(s.pan(riff, 0.2), 0.363, 0.35, 3)
        return with_room(eq(out, ('high', 140)), room, 0.16)
    if stem == 'voice':
        lead = p.sing(S.notes('voice', 0.93), n, 26, throat=1.18, source='f4', vibrato=0.4, glide=0.06)
        double = p.sing(S.notes('voice', 0.93), n, 27, throat=1.1, source='g4', vibrato=0.3, glide=0.07, detune=-0.06, spread=0.006)
        back = p.choir(S.notes('back', 0.94), n, 28, 5, 1.0, 1.22)
        lead = s.press(lead, -20, 3, 0.006, 0.12)
        out = s.pan(lead, 0.0) + 0.3 * s.pan(double, 0.3) + 0.6 * back
        out = eq(out, ('peak', 450, 0.9, -2), ('peak', 3200, 0.8, 3))
        vault = s.room(9, 1.7, 1.8, 4800, 0.4, 0.025)
        return with_room(out + 0.16 * s.echo(out, 0.363, 0.35, 3), vault, 0.27)
    font = p.Font()
    out = 1.3 * glue(p.drum(p.small(), S.hits('small'), n, 29), {}, 0)
    old = p.Sampler('vcsl/Aerophones/Edge-blown Aerophones/Renaissance Organ/Full/*.wav', 12)
    out += with_room(1.0 * eq(old.play(S.notes('organ'), n, 30, 0.015, 0.01, 0.2), ('high', 60)), s.room(9, 2.2, 1.8, 4500, 0.4, 0.02), 0.5)
    clav = font.play(7, S.notes('clav', 0.8), n, 31, 0.04)
    e = 500 * 5 ** s.np.clip(s.follow(clav, 0.004, 0.12) / 0.12, 0, 1)
    out += 0.8 * s.pan(p._sweep(clav.mean(1), e, 2.0), -0.45)
    bows = p.Sampler('vsco/Strings/Violin Section/susVib/*_v2.wav', 12)
    out += 0.9 * s.duck(bows.play(S.notes('strings', 0.98), n, 32, 0.05, 0.03, 0.18), kicks, 2)
    return with_room(out, room, 0.2)
