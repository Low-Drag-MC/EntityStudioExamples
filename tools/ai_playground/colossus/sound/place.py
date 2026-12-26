"""The valley: how it sounds in the morning, how it blossoms, and the few notes that say it is over."""
import numpy as np

import players as p
import sound as s
from climber import held
from earth import clip, falling, piece, quiet, rubble, valley
from sound import SR, count, eq, lay, line

BELLS = 'vcsl/Idiophones/Struck Idiophones/'
# small bells and the note each of them really has (Hz)
SMALL = ((BELLS + 'Hand Bells, Nepalese/HB_1.wav', 1099.1), (BELLS + 'Hand Bells, Nepalese/HB_2.wav', 944.7),
         (BELLS + 'Hand Bells, Nepalese/HB_3.wav', 1942.6), (BELLS + 'Bell Tree/Individual/BellTree_Hit_D5_rr1_Mid.wav', 1173.3),
         (BELLS + 'Bell Tree/Individual/BellTree_Hit_F#5_rr1_Mid.wav', 1479.7), ('fsd/131348.wav', 1023.0))
WIND = 'yell-040201LowerGeyserBasinWindInTreesBinaural01011'


def small_bell(k, midi, seconds=2.2):
    path, hz = SMALL[k % len(SMALL)]
    x = s.read(path, 1)
    x = eq(quiet(x, 1.2)[s.onset(x, 0.1):], ('high', 500), ('high', 500))
    ratio = s.midi_hz(midi) / hz
    n = min(count(seconds), int(len(x) / ratio) - 8)
    return s.level(s.fade(s.respeed(x, ratio, n), 0.0005, min(0.6, 0.4 * n / SR)))


# ---- birds: (recording, from, to)

BIRDS = {
    'meadowlark': ('yell-YELLWEME20150425ms', 2.05, 3.75), 'meadowlark2': ('yell-YELLWEME20150425ms', 11.45, 13.15),
    'meadowlark3': ('yell-YELLWEME20150425ms', 20.9, 22.6), 'thrush': ('nri-HermitThrushYOSE', 1.1, 2.8),
    'thrush2': ('nri-HermitThrushYOSE', 4.75, 6.6), 'vireo': ('yell-YELLWarblingVireoMammoth20150614T29ms', 1.6, 3.5),
    'vireo2': ('yell-YELLWarblingVireoMammoth20150614T29ms', 9.0, 11.1), 'finch': (241333, 5.2, 7.7), 'finch2': (241333, 13.2, 14.9),
}
KEPT = {}


def bird(name, far=0.5):
    """One phrase of a real bird with nothing around it. What is far away has lost its highs."""
    if name not in KEPT:
        file, a, b = BIRDS[name]
        x = clip(file)[count(max(0, a - 1.0)):count(b + 1.0)]
        x = quiet(eq(x, ('high', 1300), ('high', 1300), ('high', 1300)), 2.2, 0.0)
        x = x[count(min(1.0, a)):][:count(b - a)]
        KEPT[name] = s.level(s.fade(x, 0.06, 0.25))
    return eq(KEPT[name], ('low', 9000 - 5000 * far, 0.6))


def bloom():
    """Flowers open over the whole valley: one bell here, one there, everywhere, then a breeze, and the birds begin."""
    n, rng = count(5.0), np.random.default_rng(800)
    out = np.zeros(n)
    # D major without its half tones; the first bells are low and few
    scale = (74, 76, 78, 81, 83, 86, 88, 90, 93, 95, 98)
    at = np.sort(3.3 * rng.beta(1.5, 1.9, 34)) + 0.02
    at[0] = 0.01
    for k, t in enumerate(at):
        u = t / 3.4
        top = 4 + int(6 * min(1, u * 1.4))
        midi = scale[int(np.clip(rng.normal(top * 0.6, 2.2), 0, 10))]
        lay(out, small_bell(rng.integers(6), midi, rng.uniform(1.4, 2.4)), count(t), rng.uniform(0.25, 1.0) * (0.55 + 0.45 * np.sin(np.pi * min(1, u))))
    chimes = s.read(BELLS + 'Mark Trees/Legacy/windchimes_slowAsc1.wav', 1)[count(2.6):count(7.4)]
    lay(out, s.level(s.fade(eq(quiet(chimes, 1.2), ('high', 900), ('low', 7500)), 0.5, 1.4)), count(0.1), 0.40)
    # glass and bronze under it, hardly heard
    warm = held(240934, 0.5, 8.0, n, 146.83 / 107.8) + 0.6 * held(415138, 0.5, 7.5, n, 220.0 / 182.2) + 0.4 * held(389524, 0.5, 7.0, n, 369.99 / 561.1)
    out = s.level(out) + 0.22 * s.level(warm) * line(n, (0, 0), (1.6, 1), (3.0, 0.8), (5, 0))
    # the breeze goes through leaves and petals
    leaves = s.longer(eq(clip(368453)[count(4.0):count(8.2)], ('high', 350), ('low', 6500)), n)
    wind = eq(clip(WIND)[count(64):count(64) + n], ('high', 150), ('low', 3500))
    breeze = line(n, (0, 0.05), (1.2, 0.35), (2.4, 1.0), (3.6, 0.6), (5.0, 0.15))
    out += 0.20 * s.level(leaves) * breeze ** 1.4 + 0.30 * s.level(wind) * breeze
    for name, t, gain, far in (('meadowlark', 2.45, 0.26, 0.3), ('vireo2', 3.15, 0.13, 0.6), ('thrush', 3.05, 0.12, 0.7)):
        x = bird(name, far)
        lay(out, x[:n - count(t)], count(t), gain)
    return s.master(s.fade(valley(out, 0.30, 14, 2.6), 0.004, 0.9), -20.0, top=-4.0)


def won():
    """It is over, and nobody has lost: the theme once in D major, by zither and flute, and bells behind the last note."""
    n = count(7.0)
    beat = 0.45
    ring = lambda notes: [(0.62 + b * beat, l * beat, s.note(m), v, st) for b, l, m, v, st in notes]
    z = p.zither()
    out = 1.2 * p.drawn(z, n, 0.62, [s.note(m) for m in ('D3', 'A3', 'D4', 'F#4', 'A4', 'D5')], 0.55, 901, 0.75)
    tune = ((0, 1.5, 'D5', .8, 'v'), (1.5, .5, 'A4', .55, 'n'), (2, 1, 'D5', .7, 'n'), (3, 1, 'E5', .75, 'n'), (4, 3, 'F#5', .9, 'v'), (7, .5, 'E5', .6, 'n'),
            (7.5, .5, 'D5', .6, 'n'), (8, 4.5, 'D5', .8, 'v'))
    under = ((0, 4, 'D3', .6, 'n'), (1, 2, 'A3', .4, 'n'), (4, 3, 'G2', .6, 'n'), (5, 2, 'D4', .4, 'n'), (6, 1, 'B3', .4, 'n'), (7, 1, 'A2', .55, 'n'), (8, 5, 'D3', .65, 'n'),
             (8.5, 4, 'A3', .45, 'n'), (9, 4, 'D4', .45, 'n'), (9.5, 4, 'F#4', .5, 'n'), (10, 4, 'A4', .5, 'n'))
    out += 1.1 * p.pluck(z, ring(tune), n, 902, 0.006, ring_on=1.2, damp=1.6) + 0.95 * p.pluck(z, ring(under), n, 903, 0.008, ring_on=1.2, damp=1.8)
    pipe = ((0, 1.5, 'D5', .62, 's'), (1.5, .5, 'A4', .5, 'n'), (2, 1, 'D5', .6, 'n'), (3, 1, 'E5', .65, 'n'), (4, 3, 'F#5', .78, 'g'), (7, .5, 'E5', .55, 'n'), (7.5, .5, 'D5', .55, 'n'),
            (8, 4, 'A5', .62, 'g'))
    out += 1.25 * p.breathe(p.Pipe(), ring(pipe), n, 904, air=0.3)
    out = out.mean(1)
    x = s.level(out)
    lay(x, held(240934, 0.4, 10.5, n - count(0.62), 146.83 / 107.8) * line(n - count(0.62), (0, 0.4), (3.4, 0.5), (4.0, 1.0), (6.4, 0)), count(0.62), 0.16)
    for t, midi, gain, k in ((8, 86, 0.34, 3), (8.5, 90, 0.26, 4), (9, 93, 0.24, 0), (10, 98, 0.18, 4), (4, 90, 0.16, 3), (0, 86, 0.14, 0)):
        lay(x, small_bell(k, midi, 2.4), count(0.62 + t * beat), gain)
    wet = s.convolve(eq(x, ('high', 180)), s.room(905, 2.6, 2.2, 4600, 0.5, 0.02).mean(1))[:n]
    x = s.level(x) + 0.32 * s.level(wet)
    return s.master(s.fade(x, 0.002, 1.6), -16.0, top=-3.0)


def valley_loop():
    """A mountain meadow in the morning, in stereo: light wind in grass and far trees, a spring on the left, a bird now and then."""
    n, over = count(24.0), count(3.0)
    long = n + over
    rng = np.random.default_rng(820)
    wind = s.read(f'nps/{WIND}.mp3', 2)[count(52):count(52) + long]
    wind = eq(wind, ('high', 110), ('peak', 200, 0.7, -4), ('low', 6500))
    trees = s.looped(wind / np.sqrt(np.mean(wind ** 2)) * 0.1, n, over)
    # grass near by: the same leaves on both sides, but not at the same time
    leaf = clip(368453)[count(3.6):count(8.3)]
    grass = np.zeros((n, 2))
    for side in range(2):
        t = 0.0
        while t < n / SR - 0.01:
            a = rng.uniform(0, 1.6)
            x = s.fade(eq(leaf[count(a):count(a + 3.0)], ('high', 500), ('low', 7000)), 1.2, 1.2)
            s.ring_lay(grass[:, side], s.level(x), count(t), rng.uniform(0.3, 1.0))
            t += 1.8
    # the spring: near the ground, small
    water = np.zeros((n, 2))
    for file, a, gain, where in ((403048, 0.4, 0.7, -0.55), (403047, 0.3, 0.5, -0.75), (388733, 2.0, 0.25, -0.3)):
        x = eq(clip(file), ('high', 350), ('low', 5200))
        x = s.longer(x[count(a):], long + count(1))
        water += gain * s.pan(s.level(s.looped(x, n, count(1.0))), where)
    out = 0.60 * trees + 0.16 * grass + 0.17 * water
    # five phrases in 24 seconds, none of them near
    room = s.room(821, 2.4, 3.0, 3800, 0.4, 0.04)
    birds, dry = np.zeros((n, 2)), np.zeros((n, 2))
    for name, t, where, gain, far in (('meadowlark', 2.2, 0.55, 0.20, 0.5), ('thrush', 7.6, -0.5, 0.14, 0.8), ('vireo', 12.4, 0.15, 0.12, 0.7),
                                      ('meadowlark3', 16.6, 0.8, 0.12, 0.85), ('finch', 20.6, -0.7, 0.10, 0.9)):
        x = s.pan(bird(name, far), where) * gain
        s.ring_lay(dry, x, count(t))
        s.ring_lay(birds, x, count(t), 0.5 + far)
    out += 0.8 * dry + 1.0 * s.ring_convolve(birds, room)
    return out * s.db(-32.0 - s.loudness(np.tile(out, (2, 1))))
