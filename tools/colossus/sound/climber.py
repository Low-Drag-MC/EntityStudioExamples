"""The small person on the giant's back: hands and feet in moss, the sword, and the bronze mirrors. One channel."""
import numpy as np

import sound as s
from earth import after, blow, clip, cluster, falling, piece, quiet, rubble, thick, valley, wobble
from sound import SR, TAU, count, eq, lay, line

GLASS = 'vcsl/Idiophones/Friction Idiophones/Wine Glasses/Sustains/'


# ---- hands and feet

def moss(n, rng, at=0.0, size=1.0, dark=3800):
    """A handful of thick wet moss: a boot in long grass and a hand in leaves, both only a tenth of a second, and a soft thud."""
    out = np.zeros(n)
    a, b = ((0.98, 1.22), (1.36, 1.60), (1.62, 1.88), (0.58, 0.82))[rng.integers(4)]
    lay(out, piece(411148, a, b, 0.80 * rng.uniform(0.9, 1.1), ('high', 180), ('low', dark), clean=1.8, ends=(0.03, 0.08)), count(at), 0.55)
    a = (0.60, 1.05, 1.52, 2.02, 3.62, 4.70)[rng.integers(6)]
    lay(out, piece(48248, a - 0.01, a + 0.14, 0.62 * rng.uniform(0.9, 1.1), ('high', 90), ('low', dark * 0.8), clean=1.0, ends=(0.008, 0.06)),
        count(at + 0.02), 0.45)
    a = rng.uniform(1.12, 1.3)
    lay(out, piece(319206, a, a + 0.16, 0.8, ('high', 150), ('low', dark), clean=1.2, ends=(0.03, 0.08)), count(at + 0.03), 0.6)
    a = (1.33, 2.02, 4.14, 6.94)[rng.integers(4)]
    lay(out, piece(429802, a - 0.02, a + 0.16, 0.9 / size ** 0.4, ('high', 45), ('low', 900), clean=0.8, ends=(0.004, 0.1)), count(at + 0.03),
        0.5 * size)
    return out


def cloth(n, rng, at=0.0, seconds=0.2, dark=3000):
    """A sleeve or a coat that moves."""
    a = rng.uniform(8.05, 8.2)
    out = np.zeros(n)
    lay(out, piece(97167, a, a + seconds, 0.95, ('high', 160), ('low', dark), clean=0.8, ends=(0.04, 0.09)), count(at), 0.5)
    lay(out, piece(389170, 0.12, 0.12 + seconds, 0.95 * rng.uniform(0.9, 1.1), ('high', 90), ('low', dark), clean=0.6, ends=(0.02, 0.09)),
        count(at), 0.7)
    return out


def grab(k):
    n, rng = count(0.3), np.random.default_rng(500 + k)
    out = moss(n, rng, 0.0, 1.0, 4200) + 0.25 * cloth(n, rng, 0.02, 0.2)
    return s.master(s.fade(out, 0.004, 0.09), -24.0, top=-7.0)


def climb(k):
    n, rng = count(0.25), np.random.default_rng(520 + k)
    out = moss(n, rng, 0.0, 0.6, 3200) + 0.35 * cloth(n, rng, 0.03, 0.17, 2400)
    return s.master(s.fade(out, 0.012, 0.09), -27.0, top=-10.0)


def hop(k):
    n, rng = count(0.3), np.random.default_rng(540 + k)
    out = 0.8 * cloth(n, rng, 0.0, 0.24, 4200) + 0.7 * moss(n, rng, 0.0, 1.0, 3600)
    lay(out, piece(380488, 2.45, 2.75, 0.85, ('high', 200), ('low', 3000), ends=(0.05, 0.12)), 0, 0.12)
    return s.master(s.fade(out, 0.003, 0.1), -24.0, top=-7.0)


def slip(k):
    """Hands and knees scrape down over bare stone before they hold again."""
    n, rng = count(0.5), np.random.default_rng(560 + k)
    out = np.zeros(n)
    a, b = ((1.22, 1.60), (0.78, 0.98))[k]
    x = quiet(clip(390858), 1.8)[count(a):count(b)]
    m = count((0.42, 0.38)[k])
    x = s.respeed(x, len(x) / m * line(m, (0, 1.25), (m / SR, 0.75)), m)
    lay(out, s.level(s.fade(eq(x, ('high', 250), ('low', 5200)), 0.02, 0.14)), 0, 0.8)
    lay(out, piece(368258, (2.20, 1.86)[k], (2.42, 2.02)[k], 0.62, ('high', 180), ('low', 4500), clean=1.2, ends=(0.02, 0.1)), count(0.03), 0.35)
    out += 0.5 * cloth(n, rng, 0.0, 0.3, 3500) + 0.35 * moss(n, rng, 0.26, 1.0, 3000)
    out += falling(n, rubble(rng, 0.10, 0.34, 7, ('pebble',), (0.9, 1.3), 0.30, 1.0, (3000, 7500)), rng)
    return s.master(s.fade(out, 0.004, 0.1), -21.0, top=-5.0)


def roll():
    """Over the shoulder and up again: cloth, moss, cloth."""
    n, rng = count(0.5), np.random.default_rng(580)
    out = cloth(n, rng, 0.0, 0.42, 3600) + 0.7 * moss(n, rng, 0.05, 1.3, 3200) + 0.7 * moss(n, rng, 0.17, 1.6, 2600)
    out += 0.8 * moss(n, rng, 0.31, 1.0, 3400)
    lay(out, piece(389665, 0.49, 0.75, 1.25, ('high', 60), ('low', 700), ends=(0.01, 0.1)), count(0.11), 0.5)
    return s.master(s.fade(out, 0.01, 0.1), -21.0, top=-5.0)


def land(k):
    """Both feet and a hand."""
    n, rng = count(0.5), np.random.default_rng(600 + k)
    out = 0.9 * moss(n, rng, 0.0, 1.7, 3800) + 0.6 * moss(n, rng, 0.045, 1.2, 3400) + 0.5 * cloth(n, rng, 0.02, 0.3, 3000)
    lay(out, piece(389665, 0.515, 0.80, (1.35, 1.25, 1.45)[k], ('high', 55), ('low', 1100), ends=(0.001, 0.12)), 0, 0.8)
    out += falling(n, rubble(rng, 0.09, 0.25, 4, ('pebble', 'clod'), (0.8, 1.2), 0.16, 1.0, (2500, 5500)), rng)
    out = after(out, (0, 0), (0.12, 0), (0.3, -9), (0.5, -28))
    return s.master(s.fade(out, 0.001, 0.14), -21.0, top=-4.0)


def hurt(k):
    """A dull hit that is felt more than heard."""
    n, rng = count(0.4), np.random.default_rng(620 + k)
    out = 0.8 * blow(n, 0, (92, 84)[k], 0.11, rng, 0.7)
    lay(out, piece(336487, 0.0, 0.4, (1.25, 1.12)[k], ('high', 50), ('low', 2600), ends=(0.0005, 0.12)), 0, 0.9)
    lay(out, piece(14186, 1.775, 2.1, (0.95, 0.85)[k], ('high', 70), ('low', 4200), ends=(0.001, 0.12)), 0, 0.8)
    lay(out, piece(389665, 0.515, 0.75, 1.1, ('high', 60), ('low', 1800), ends=(0.001, 0.1)), 0, 0.7)
    out = after(thick(out, 1.7, -18, 3, 0.05), (0, 0), (0.05, 0), (0.2, -12), (0.4, -30)) + 0.12 * cloth(n, rng, 0.05, 0.25)
    return s.master(s.fade(out, 0.0004, 0.12), -19.0, top=-3.0)


def heartbeat(n, rng, at, gain):
    """One beat of a heart, heard from inside: two soft valves."""
    out = np.zeros(n)
    for t, speed, g in ((0.0, 0.74, 1.0), (0.18, 0.92, 0.62)):
        lub = piece(336487, 0.0, 0.30, speed, ('high', 45), ('low', 480), ends=(0.010, 0.14))
        lub = lub * s.fall(np.arange(len(lub)) / SR, 0.16)
        lay(out, lub, count(at + t), 0.9 * g * gain)
        knock = piece(389665, 0.515, 0.7, 1.15 * speed, ('high', 90), ('low', 420), ends=(0.006, 0.1))
        lay(out, knock, count(at + t), 0.6 * g * gain)
    return out


def tired():
    n, rng = count(0.5), np.random.default_rng(640)
    out = heartbeat(n, rng, 0.012, 1.0)
    return s.master(s.fade(eq(s.bend(s.level(out), 2.2, 0.15, 2), ('low', 900)), 0.006, 0.1), -20.0, top=-5.0)


def struck_down():
    """The blow, the body on the ground, and one low string bell: it is lost, but nobody is laughed at."""
    n, rng = count(1.2), np.random.default_rng(660)
    out = 0.9 * blow(n, 0, 70, 0.22, rng, 0.8)
    lay(out, piece(336487, 0.0, 0.8, 0.85, ('high', 40), ends=(0.0005, 0.2)), 0, 0.9)
    lay(out, piece(389665, 0.515, 1.1, 0.95, ('high', 40), ends=(0.001, 0.2)), count(0.30), 0.75)
    out += 0.5 * cloth(n, rng, 0.05, 0.4, 3200) + 0.5 * moss(n, rng, 0.30, 1.8, 3000) + 0.35 * cloth(n, rng, 0.38, 0.3, 2600)
    out += falling(n, cluster(rng, 0.0, 4, 'stone', 0.7, 0.02, 0.5, 4000) +
                   rubble(rng, 0.3, 0.7, 8, ('pebble', 'clod'), (0.6, 1.1), 0.2, 1.2, (2000, 5000)), rng)
    # a bronze bowl that sinks as if a finger lay on it
    bowl = ringing(76887, 1.13, n, line(n, (0, 74.2 / 98.6), (0.35, 74.2 / 98.6), (1.2, 69.8 / 98.6)))
    out = after(out, (0, 0), (0.5, 0), (1.2, -14)) + 0.55 * bowl * line(n, (0, 0), (0.02, 1), (0.6, 0.7), (1.2, 0.0))
    return s.master(s.fade(valley(out, 0.12), 0.0004, 0.35), -17.0, top=-3.0)


# ---- bronze

def ringing(name, begin, n, ratio, *steps, attack=0.0008):
    """A bell or a bowl from its stroke on, at another pitch."""
    x = clip(name)[count(begin):]
    y = s.respeed(x, ratio, min(n, int(len(x) / np.max(ratio)) - 8))
    y = s.level(s.fade(eq(y, *steps) if steps else y, attack, 0.05))
    return lay(np.zeros(n), y, 0)


def held(name, begin, end, n, ratio=1.0, *steps):
    """The same without its dying away: every band of the tail is brought back to the level it began with."""
    x = clip(name)[count(begin):count(end)]
    out = np.zeros_like(x)
    for low, high in ((60, 260), (260, 700), (700, 1250), (1250, 2200), (2200, 4200)):
        band = eq(x, ('high', low), ('high', low), ('low', high), ('low', high))
        t = np.arange(len(band)) / SR
        loud = np.log(s.follow(band, 0.2, 0.4) + 1e-6)
        slope, first = np.polyfit(t, loud, 1)
        out += band * np.exp(-np.clip(slope, -3, 0) * t)
    y = s.respeed(out, ratio, min(n, int(len(out) / np.max(ratio)) - 8))
    y = s.level(s.fade(eq(y, *steps) if steps else y, 0.002, min(0.4, 0.2 * len(y) / SR) if len(y) < n else 0))
    return lay(np.zeros(n), y, 0)


def raise_():
    """The sword gathers light: bowls of bronze that nobody struck swell and rise by a fifth."""
    n, rng = count(1.2), np.random.default_rng(680)
    up = 2 ** (line(n, (0, -5.0), (0.25, -3.6), (0.8, -0.4), (1.0, 0.0), (1.2, 0.0)) / 12)
    out = 0.8 * held(240934, 0.35, 4.0, n, up * 146.8 / 107.8) + 0.55 * held(415138, 0.4, 5.0, n, up * 220.0 / 182.2)
    out += 0.40 * held(389524, 0.6, 5.0, n, up * 293.7 / 561.1)
    out += 0.16 * held(400605, 0.6, 5.0, n, up * 440.0 / 537.0) * line(n, (0, 0), (0.5, 0.2), (1.1, 1), (1.2, 1))
    air = s.sweep(rng.normal(size=n), 900 * up ** 2 * line(n, (0, 0.6), (1.2, 2.4)), 1.6)
    out = s.level(out) * (1 + 0.10 * wobble(n, 7, rng)) + 0.07 * s.level(air)
    swell = line(n, (0, 0.0), (0.15, 0.22), (0.6, 0.55), (1.05, 1.0), (1.2, 0.75))
    return s.master(s.fade(out * swell, 0.03, 0.14), -19.5, top=-6.0)


def sword(k, speed=1.0, *steps):
    return piece((326838, 326800, 326848, 326782, 326795)[k % 5], 0.0, None, speed, *steps, ends=(0.0002, 0.1))


def plunge(k):
    """The blade goes into the mirror: the bronze cracks, what lies on it breaks like glass, and the disc rings, wounded."""
    n, rng = count(1.4), np.random.default_rng(700 + k)
    out = 0.75 * blow(n, 0, (88, 96, 82)[k], 0.20, rng, 1.0)
    lay(out, piece(336487, 0.0, 0.7, 1.05, ('high', 45), ends=(0.0005, 0.2)), 0, 0.6)
    lay(out, piece(434339, (2.36, 4.16, 5.78)[k], (2.9, 4.8, 6.3)[k], 0.72, ('high', 60), ends=(0.002, 0.2)), 0, 0.55)
    lay(out, sword(k, 0.86, ('peak', 3500, 0.7, -3)), 0, 0.70)
    lay(out, piece((386103, 386106, 386105)[k], 0.0, 0.75, 0.55, ('high', 60), ends=(0.0003, 0.3)), 0, 0.50)
    # the crack runs through it
    lay(out, piece((276939, 276938, 194685)[k], (1.85, 1.86, 0.43)[k], (2.75, 2.75, 1.4)[k], (0.80, 0.86, 0.75)[k], ('high', 120), ('low', 9000),
                   ends=(0.0005, 0.25)), count(0.012), 0.62)
    rows = cluster(rng, 0.0, 5, 'stone', 0.75, 0.01, 0.7, 6000)
    out = after(thick(out + falling(n, rows, rng), 1.7, -17, 3, 0.07), (0, 0), (0.08, 0), (0.35, -9), (0.8, -20), (1.4, -36))
    # the disc: a low bowl and a higher one that is out of tune with it, for it is cracked
    low = ringing(415137, 0.02, n, (146.8, 174.6, 130.8)[k] / 182.2)
    high = ringing(389522, 0.02, n, (293.7, 349.2, 261.6)[k] / 561.1 * 1.012)
    bell = ringing(402382, 3.9, n, (293.7, 349.2, 261.6)[k] / 400.0, ('high', 200))
    tone = 0.75 * low + 0.45 * high + 0.55 * bell
    out += 0.72 * s.level(tone) * s.fall(np.arange(n) / SR, (1.2, 1.1, 1.3)[k])
    # splinters that fall and hop
    shards = piece((203379, 203380, 172000)[k], (0.09, 0.1, 1.04)[k], (0.78, 0.8, 2.0)[k], 0.92, ('high', 900), ends=(0.01, 0.2))
    lay(out, shards, count(0.22), 0.20)
    out += falling(n, rubble(rng, 0.1, 0.9, 9, ('pebble',), (0.8, 1.3), 0.12, 1.3, (3000, 8000)), rng)
    return s.master(s.fade(valley(out, 0.16), 0.0002, 0.45), -14.0, top=-1.6, shave=5)


def clang(k):
    """The blade bounces off a mirror that is closed: hard, dead, disappointing."""
    n, rng = count(0.9), np.random.default_rng(720 + k)
    out = np.zeros(n)
    lay(out, sword(k + 3, (1.0, 0.80)[k], ('highshelf', 3200, 0.7, (-5, -10)[k])), 0, 0.8)
    lay(out, piece((386102, 386100)[k], 0.0, 0.75, (0.90, 0.84)[k], ('high', 120), ends=(0.0003, 0.25)), 0, 0.55)
    out += 0.45 * blow(n, 0, 130, 0.07, rng, 0.6)
    lay(out, piece(434339, (7.52, 8.93)[k], (7.9, 9.3)[k], 0.9, ('high', 80), ends=(0.002, 0.15)), 0, 0.5)
    ring = ringing(389523, 0.0, n, (0.80, 0.755)[k]) + 0.6 * ringing(415136, 0.02, n, (1.33, 1.255)[k])
    out += 0.30 * s.level(ring) * s.fall(np.arange(n) / SR, 0.45)
    # the blade shivers in the hand
    shiver = 1 + 0.5 * np.sin(TAU * 31 * np.arange(n) / SR) * line(n, (0, 0), (0.05, 1), (0.35, 0), (0.9, 0))
    return s.master(s.fade(valley(out * shiver, 0.12), 0.0002, 0.35), -17.5, top=-3.0)


def seal_breaks():
    """The mirror bursts: one great stroke of a bell, bronze and glass fly, and then it grows warm: the pain is over."""
    n, rng = count(4.0), np.random.default_rng(740)
    t = np.arange(n) / SR
    out = 0.9 * blow(n, 0, 60, 0.5, rng, 0.9) + 0.0
    lay(out, piece(389665, 0.515, 1.3, 0.62, ('high', 35), ends=(0.0008, 0.3)), 0, 0.6)
    lay(out, piece(276939, 1.85, 2.9, 0.62, ('high', 80), ends=(0.0004, 0.4)), 0, 0.8)
    lay(out, piece(194684, 0.335, 1.7, 0.70, ('high', 120), ends=(0.0004, 0.4)), count(0.01), 0.55)
    lay(out, piece(386106, 0.0, 0.75, 0.42, ('high', 50), ends=(0.0003, 0.4)), 0, 0.45)
    lay(out, sword(2, 0.62), 0, 0.45)
    rows = cluster(rng, 0.0, 8, 'stone', 0.55, 0.03, 0.7, 6000)
    out = after(thick(out + falling(n, rows, rng), 1.7, -18, 3, 0.1), (0, 0), (0.1, 0), (0.5, -8), (1.2, -20), (3, -44))
    # the bell, on D, with its lower octave and the fifth above
    bell = ringing(155460, 10.80, n, 146.83 / 145.6) + 0.45 * ringing(402382, 3.88, n, 293.7 / 399.5, ('high', 150))
    bell += 0.65 * ringing(240934, 0.18, n, 146.83 / 107.8) + 0.35 * ringing(389524, 0.0, n, 587.3 / 561.1)
    out += 0.95 * s.level(bell) * line(n, (0, 1), (2.2, 0.8), (4.0, 0.55))
    # what flies comes down
    for at, name, a, b, speed, gain in ((0.42, 203379, 0.09, 0.78, 0.85, 0.24), (0.75, 172000, 1.04, 2.2, 0.8, 0.22), (1.15, 204185, 2.05, 3.0, 0.95, 0.14)):
        lay(out, piece(name, a, b, speed, ('high', 700), ('low', 9000), clean=1.0, ends=(0.02, 0.3)), count(at), gain)
    out += falling(n, rubble(rng, 0.35, 1.8, 20, ('pebble', 'stone'), (0.6, 1.2), 0.22, 1.4, (2500, 8000)), rng)
    # the warmth: glasses that sing in D major, and bowls that swell instead of dying
    warm = np.zeros(n)
    for file, base, midi, gain in (('Slow/glass4_D5_Slow_2_Main', 74, 74, 0.7), ('Slow/glass2_F#4_Slow_1_Main', 66, 66, 0.8), ('Slow/glass3_A#4_Slow_1_Main', 70, 69, 0.8),
                                   ('Fast/glass1_D#4_Fast_1_main', 63, 62, 0.8), ('Slow/glass1_D#4_Slow_1_Main', 63, 57, 0.7), ('Fast/glass2_F#4_Fast_1_Main', 66, 78, 0.3)):
        x, hz = glass(file, base)
        lay(warm, s.level(s.fade(s.respeed(s.longer(x, n + count(2)), s.midi_hz(midi) / hz, n), 0.3, 0.4)), 0, gain)
    warm += 1.0 * held(240934, 0.5, 6.0, n, 146.83 / 107.8) + 0.5 * held(415138, 0.5, 7.0, n, 220.0 / 182.2)
    breath = s.ring_noise(n, {60: -30, 200: -6, 500: 0, 1500: -14, 6000: -34}, rng)
    warm = s.level(eq(warm, ('low', 3800))) + 0.10 * s.level(breath)
    out += 0.62 * warm * line(n, (0, 0), (0.9, 0.10), (1.8, 0.7), (2.5, 1.0), (3.2, 0.7), (4.0, 0.0))
    return s.master(s.fade(valley(out, 0.22, 12, 2.4), 0.0002, 0.7), -12.5, top=-1.6, shave=4)


# ---- loops

def glass(file, midi):
    """A rubbed wine glass, the steady part of it, and its true pitch."""
    x = s.read(f'{GLASS}{file}.wav', 1)
    loud = s.follow(x, 0.05, 0.2)
    on = np.nonzero(loud > 0.5 * loud.max())[0]
    x = x[on[0]:on[-1]]
    spectrum = np.abs(np.fft.rfft(x * np.hanning(len(x)), 1 << 19))
    hz = np.fft.rfftfreq(1 << 19, 1 / SR)
    near = np.abs(12 * np.log2(np.maximum(hz, 1) / s.midi_hz(midi))) < 1.0
    return x / loud[on[0]:on[-1]], hz[near][np.argmax(spectrum[near])]


def seal_hum_loop():
    """What a mirror does to the giant all day: two rubbed glasses a hair apart, so that they beat, a third far above, and the
    cold tail of a bowl."""
    n, over, rng = count(4.0), count(1.2), np.random.default_rng(760)
    long = n + over
    out = np.zeros(long)
    for file, midi, to, gain in (('Slow/glass4_D5_Slow_2_Main', 74, 587.33, 0.8), ('Fast/glass4_D5_Fast_1_Main', 74, 589.08, 0.7),
                                 ('Slow/glass3_A#4_Slow_1_Main', 70, 440.6, 0.42), ('Fast/glass3_A#4_Fast_1_Main', 70, 881.7, 0.22)):
        x, hz = glass(file, midi)
        out += gain * s.level(s.respeed(s.longer(x, 3 * long), to / hz, long))
    out = s.level(out) + 0.55 * held(389524, 0.8, 7.0, long, 1.0465) + 0.25 * held(400605, 1.0, 8.0, long, 0.8204)
    out = eq(out, ('high', 300), ('highshelf', 3000, 0.7, -4)) * (1 + 0.12 * wobble(long, 3, rng))
    air = s.ring_noise(n, {100: -40, 1500: -10, 3500: 0, 8000: -12, 16000: -40}, rng)
    out = s.level(s.looped(out, n, over)) + 0.035 * s.level(air)
    return s.level(out) * s.db(-30.0 - s.loudness(np.tile(s.level(out), 3)))


def wind_high_loop():
    """Wind up on its back: it comes in waves, whistles a little round the stones and pulls at the coat."""
    n, over, rng = count(8.0), count(2.0), np.random.default_rng(780)
    long = n + over
    gust = np.clip(0.55 + 0.75 * wobble(long, 0.55, rng), 0.12, 1.2)
    def bed(name, begin, end, speed, *steps):
        return s.longer(piece(name, begin, end, speed, *steps, ends=(0, 0)), long)

    body = bed(256862, 3.0, 20.0, 1.0, ('high', 90), ('low', 2600))
    trees = bed('yell-040201LowerGeyserBasinWindInTreesBinaural01011', 60.0, 75.0, 0.85, ('high', 80), ('low', 5000))
    grass = bed(424740, 1.0, None, 0.9, ('high', 200), ('low', 6500))
    whistle = bed(407014, 0.6, 8.0, 0.8, ('high', 350), ('low', 2400))
    coat = bed(371717, 3.6, 8.0, 0.9, ('high', 180), ('low', 2400))
    out = 0.7 * body * gust + 0.6 * trees * gust + 0.35 * grass * gust ** 1.5 + 0.16 * whistle * gust ** 2 + 0.22 * coat * gust ** 2
    hiss = s.sweep(rng.normal(size=long), 500 + 900 * gust, 0.8)
    out = s.level(out) + 0.18 * s.level(hiss * gust)
    out = s.level(s.looped(out, n, over))
    return out * s.db(-27.0 - s.loudness(np.tile(out, 2)))
