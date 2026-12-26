"""The room and what is in it, and what the player hears of himself."""
import numpy as np

import china as c
import sound as s
from foes import even
from smashes import settle
from sound import SR, TAU, count, eq, lay, line

METAL = 'vcsl/Idiophones/Struck Idiophones/'


def struck(path, begin=0.0, share=0.12):
    """A recording from the moment it is struck."""
    x = s.read(path, 1)[count(begin):]
    return s.level(x[s.onset(x, share):])


def bell(hz, seconds, t60, shine=1.0):
    """A small bell of china: a cup's resonances, the high ones gone first, each a pair that beats slowly."""
    t = s.clock(seconds)
    out = np.zeros(len(t))
    for ratio, gain in ((1, 1.0), (2.68, 0.42 * shine), (5.1, 0.24 * shine), (8.2, 0.10 * shine)):
        for off, half in ((1.0, 0.6), (1.0024, 0.4)):
            if hz * ratio < 16000:
                out += gain * half * np.sin(TAU * hz * ratio * off * t) * s.fall(t, t60 / ratio ** 0.75)
    return s.fade(out, 0.0006)


# ---- the room

def panel():
    """A plate of enamelled iron in a gold frame, shot: dang."""
    n, rng = count(1.35), np.random.default_rng(300)
    t = np.arange(n) / SR
    out = np.zeros(n)
    x = struck(METAL + 'Brake Drum/BrakeDrum1_Hammer_v3_rr1_Mid.wav')
    lay(out, s.respeed(x, 0.62, n) * s.fall(t, 1.1), 0, 0.50)
    gong = struck(METAL + 'Gong 1/gong_f.wav', share=0.05)
    lay(out, eq(s.respeed(gong, 1.9, n), ('high', 160)) * s.fall(t, 1.2) * s.ease(t / 0.01), 0, 0.55)
    # the plate itself, a sheet with a note one can place
    f, g, t60 = c.body('plate', 311, rng)
    lay(out, s.level(c.ring(c.tap(n, 0.65, rng, 0.3), f, g, np.minimum(t60 * 1.3, 0.9))), 0, 0.60)
    lay(out, bell(1244.5, 0.9, 0.8, 0.6), 0, 0.16)
    lay(out, c.crack(rng, 0.02, 1.2), 0, 0.35)
    lay(out, c.thud(120, 0.10, rng), 0, 0.35)
    return s.master(s.fade(c.tiled(out, 0.22, 0.7, 80), 0.0003, 0.4), -16.5)


def turn():
    """Gravity goes to another side: the house groans over, the air is drawn along, all the china on its shelves chatters."""
    n, rng = count(1.25), np.random.default_rng(310)
    t = np.arange(n) / SR
    swell = line(n, (0, 0.0), (0.06, 0.45), (0.45, 1.0), (0.80, 0.55), (1.0, 0.16), (1.25, 0.0)) ** 1.3
    out = np.zeros(n)
    # under everything: the floor leaves, falls away and comes back as a wall
    f = line(n, (0, 74), (0.16, 60), (0.50, 38), (0.85, 57), (1.25, 62), bent=True)
    deep = np.sin(TAU * np.cumsum(f) / SR + 0.5 * np.sin(TAU * np.cumsum(f * 0.5) / SR))
    lay(out, s.bend(1.4 * deep * swell, 1.6, 0.1, 2), 0, 0.50)
    # the groan: a drum rubbed with a rubber ball, and a heavy old door
    rub = s.level(s.read('vsco/Percussion/bassdrum_rub1_v1.wav', 1)[count(0.75):])
    lay(out, s.respeed(rub, line(n, (0, 1.7), (0.45, 1.25), (0.9, 1.55), bent=True), n) * swell, 0, 0.75)
    ball = s.level(eq(c.clip(24800)[count(1.2):], ('high', 60)))
    lay(out, s.respeed(ball, line(n, (0, 0.95), (0.5, 0.6), (1.0, 0.85), bent=True), n) * swell, 0, 0.50)
    door = c.quiet(c.clip(273466), 1.2)[count(2.95):]
    door = s.level(eq(door, ('high', 110), ('peak', 420, 0.8, 5), ('low', 5200)))
    lay(out, s.respeed(door, line(n, (0, 0.52), (0.5, 0.95), (1.0, 0.6), bent=True), n) * swell, 0, 0.75)
    # rushing air, that turns over: two bands which cross each other
    for (a, b, d), q, gain in (((420, 2400, 520), 0.9, 0.42), ((3600, 900, 2800), 1.3, 0.26)):
        x = rng.normal(size=n)
        band = s.sweep(x, line(n, (0, a), (0.46, b), (1.1, d), bent=True), q)
        lay(out, s.level(band) * swell * (1 + 0.25 * np.sin(TAU * 9 * t + rng.uniform(0, 6))), 0, gain)
    # the shelves: more and more pieces chatter, each at its own place, then they come to rest one by one
    pieces = c.bank('saucer', 'teacup', 'lid', 'small_lid', 'mugs', 'plates', 'stack', 'cup_d')
    rattle = np.zeros(n)
    for _ in range(34):
        x = pieces[rng.integers(len(pieces))][:count(0.12)]
        ratio = rng.uniform(0.75, 1.45)
        at, each = rng.uniform(0.02, 0.62), rng.uniform(0.028, 0.075)
        size = rng.uniform(0.25, 1.0)
        for k in range(rng.integers(3, 9)):
            m = count(at)
            if m >= n - 200:
                break
            y = s.respeed(x, ratio * rng.uniform(0.98, 1.02), int(len(x) / ratio))
            lay(rattle, s.fade(y, 0, 0.02), m, size * rng.uniform(0.35, 1) * (0.25 + 0.75 * swell[m] ** 0.7))
            at += each * rng.uniform(0.7, 1.3)
    lay(out, eq(rattle, ('high', 350)), 0, 0.85)
    return s.master(s.fade(c.tiled(out, 0.25, 0.8, 81, 2.0, 250), 0.004, 0.18), -13.5, shave=4)


def landed():
    """Everything that was loose has come down on its new floor and settles."""
    n, rng = count(1.05), np.random.default_rng(320)
    out = np.zeros(n)
    real = c.bank('saucer', 'rubble', 'small_lid', 'teacup', 'stack')
    falls = [(rng.exponential(0.09), np.exp(rng.uniform(np.log(0.12), np.log(1.2))), rng.uniform(0.02, 0.35),
              rng.uniform(0.25, 0.7))
             for _ in range(34)]
    lay(out, c.scatter(n, falls, rng, real, 0.8, 0.35), 0, 0.7)
    for at, hz, gain in ((0.0, 92, 0.7), (0.045, 128, 0.4), (0.13, 110, 0.3)):
        lay(out, c.thud(hz, 0.13, rng), count(at), gain)
    # a crate, a bottle that rocks until it stands
    wood = s.level(c.clip(349270)[count(0.13):][:count(0.35)])
    lay(out, eq(wood, ('high', 90), ('low', 3500)), count(0.01), 0.45)
    bottle = s.level(eq(c.clip(378867), ('high', 130)))
    lay(out, s.respeed(bottle, 1.15, count(0.6)), count(0.16), 0.30)
    lay(out, settle(rng, 0.38, 0.7, real, 0.09), count(0.36), 0.14)
    return s.master(s.fade(c.tiled(out, 0.2, 0.55, 82), 0.0005, 0.25), -19, top=-4)


def charged():
    """Two notes: the panels answer again."""
    n = count(1.35)
    out = np.zeros(n)
    cup = c.bank('cup_b')[1]
    for at, midi, gain in ((0.0, 81, 0.8), (0.13, 88, 1.0)):
        hz = s.midi_hz(midi)
        lay(out, bell(hz, 1.1, 1.3, 0.9), count(at), 0.6 * gain)
        lay(out, bell(hz * 2, 0.6, 0.5, 0.5), count(at), 0.13 * gain)
        # a real cup, tuned: it rings at 1885 Hz
        ratio = hz * 2 / 1885
        lay(out, s.respeed(cup, ratio, int(len(cup) / ratio)), count(at), 0.42 * gain)
    return s.master(s.fade(c.tiled(out, 0.16, 0.8, 83), 0.0006, 0.4), -22, top=-6)


def room_loop():
    """The hall when nothing happens: air in a large tiled room, a pipe somewhere, far away someone packs china. 12 s, a loop."""
    n, rng = count(12.0), np.random.default_rng(330)
    t = np.arange(n) / SR
    whole = lambda hz: round(hz * 12) / 12
    out = np.zeros((n, 2))
    same = s.ring_noise(n, {30: -6, 70: 0, 160: -3, 400: -12, 1200: -24, 4000: -38, 12000: -58}, rng)
    for side in range(2):
        own = s.ring_noise(n, {30: -14, 90: -3, 200: 0, 500: -8, 1500: -18, 5000: -32, 14000: -52}, rng)
        slow = 1 + 0.22 * np.sin(TAU * whole(0.17) * t + 1.7 * side) + 0.12 * np.sin(TAU * whole(0.42) * t + 2.9 * side)
        out[:, side] = 0.55 * same + 0.6 * own * slow
    # the hum: the note of the room itself, never quite still
    for hz, gain in ((55.0, 0.5), (110.0, 0.34), (164.8, 0.16), (220.0, 0.10), (329.6, 0.05)):
        for side in range(2):
            wave = 1 + 0.5 * np.sin(TAU * whole(rng.uniform(0.1, 0.5)) * t + rng.uniform(0, 6))
            out[:, side] += gain * wave * np.sin(TAU * whole(hz * rng.uniform(0.997, 1.003)) * t + rng.uniform(0, 6))
    # far-off china, mostly its echo
    dry = np.zeros((n, 2))
    pieces = c.bank('teacup', 'saucer', 'plates', 'lid', 'cup_b')
    for at, many, where, gain in ((0.9, 2, -0.7, 0.8), (3.2, 1, 0.5, 0.6), (4.75, 3, 0.8, 1.0), (7.1, 2, -0.3, 0.7),
                                  (8.9, 1, -0.9, 0.9), (10.6, 2, 0.2, 0.5)):
        for k in range(many):
            x = pieces[rng.integers(len(pieces))]
            s.ring_lay(dry, s.pan(eq(x, ('low', 3200), ('high', 400)), where), count(at + 0.17 * k + rng.uniform(0, 0.06)),
                       gain * rng.uniform(0.5, 1))
    far = s.ring_convolve(dry, s.room(90, 2.6, 3.0, 3500, 0.5, 0.03))
    out += 2.6 * far / (np.abs(far).max() + 1e-9) + 0.12 * dry
    return even(s.ring_eq(out, ('high', 38)), -34)


def gust_loop():
    """Air past one's ears while one falls. 4 s, a loop."""
    n, rng = count(4.0), np.random.default_rng(340)
    t = np.arange(n) / SR
    whole = lambda hz: round(hz * 4) / 4
    x = s.ring_noise(n, {40: -14, 120: -2, 300: 0, 800: -4, 2500: -12, 7000: -24, 16000: -44}, rng)
    # it buffets: the filter and the loudness wander together, a whole number of times in the loop
    sway = sum(g * np.sin(TAU * whole(hz) * t + rng.uniform(0, 6)) for hz,
               g in ((0.5, 0.5), (1.25, 0.35), (2.75, 0.3), (5.25, 0.22), (8.5, 0.14)))
    twice = np.concatenate([x, x])
    moving = s.sweep(twice, np.concatenate([520 * 2 ** (0.75 * sway)] * 2), 0.9)[n:]
    ear = s.sweep(twice, np.concatenate([2100 * 2 ** (0.5 * np.roll(sway, count(0.05)))] * 2), 1.4)[n:]
    low = s.ring_eq(x, ('low', 170))
    out = s.level(moving) * (1 + 0.4 * sway) + 0.42 * s.level(ear) * (1 + 0.55 * sway) + 0.5 * s.level(low) * (1 + 0.3 * sway)
    return even(s.ring_eq(out, ('high', 45)), -22)


# ---- things

def crate(k):
    """A crate of thin boards knocks on tiles; what is packed in it is heard for a moment."""
    n, rng = count(0.62), np.random.default_rng(400 + k)
    out = np.zeros(n)
    number, begin, ratio = ((349266, 0.33, 0.95), (349264, 0.42, 1.0), (349272, 0.35, 0.9))[k]
    wood = eq(c.clip(number)[count(begin):][:count(0.55)], ('high', 80))
    lay(out, s.fade(s.respeed(s.level(wood), ratio, min(n, int(len(wood) / ratio))), 0.0004, 0.1), 0, 0.85)
    # the box: boards and the air between them
    f = (178, 205, 162)[k] * np.array([1, 1.62, 2.18, 2.9, 3.7, 4.9, 6.3])
    lay(out, s.level(c.ring(c.tap(count(0.25), 0.25, rng, 0.8), f, 0.8 ** np.arange(7), 0.09 / (f / f[0]) ** 0.6)), 0, 0.55)
    knock = s.level(c.clip(104001)[count((0.33, 1.02, 5.55)[k]):][:count(0.2)])
    lay(out, eq(knock[s.onset(knock, 0.2, 0.2):], ('high', 120)), 0, 0.45)
    lay(out, c.thud((95, 104, 88)[k], 0.12, rng), 0, 0.45)
    inside = c.bank('saucer', 'teacup', 'stack')
    for at in (0.035, 0.085, 0.12):
        lay(out, eq(inside[rng.integers(len(inside))][:count(0.1)], ('low', 3000), ('high', 500)), count(at + rng.uniform(0, 0.02)),
            0.10)
    return s.master(s.fade(c.tiled(out, 0.18, 0.5, 84), 0.0004, 0.15), -19, top=-3.5)


def barrel(k):
    """A lacquered barrel full of powder: rounder, harder, and it rolls on a little."""
    n, rng = count(0.70), np.random.default_rng(410 + k)
    out = np.zeros(n)
    f = (236, 214)[k] * np.array([1, 1.47, 2.09, 2.56, 3.39, 4.08, 5.45, 7.0])
    lows = 'vcsl/Idiophones/Struck Idiophones/Slit Drum/LogDrum' + ('Hi_MedM_v3_rr1_Sum.wav', 'Lo_MedM_v3_rr1_Sum.wav')[k]
    for at, gain in ((0.0, 1.0), ((0.155, 0.19)[k], 0.45), ((0.245, 0.305)[k], 0.2)):
        lay(out, s.level(c.ring(c.tap(count(0.3), 0.5, rng, 0.6), f, 0.82 ** np.arange(8) * rng.uniform(0.6, 1, 8),
                                0.13 / (f / f[0]) ** 0.7)), count(at), 0.75 * gain)
        x = struck(lows)
        lay(out, s.respeed(x, (1.15, 1.35)[k], count(0.25)) * s.fall(s.clock(0.25), 0.2), count(at), 0.45 * gain)
        knock = s.level(c.clip(104000)[count((0.12, 0.66)[k]):][:count(0.16)])
        lay(out, knock[s.onset(knock, 0.2, 0.1):], count(at), 0.45 * gain)
        lay(out, c.crack(rng, 0.01, 0.6), count(at), 0.14 * gain)
    # rolling: the hoops go over the joints of the tiles
    m = count(0.42)
    roll = s.sweep(rng.normal(size=m), 310, 1.8) * line(m, (0, 0.6), (0.42, 0)) * (0.6 + 0.4 * np.sin(TAU * 13 * s.clock(0.42)))
    lay(out, s.level(roll), count(0.2), 0.13)
    lay(out, c.thud(100, 0.11, rng), 0, 0.4)
    return s.master(s.fade(c.tiled(out, 0.18, 0.5, 85), 0.0004, 0.15), -18.5, top=-3.5)


def fuse_loop():
    """A fuse burns: fizz, spit, sparks on lacquer. 3 s, a loop."""
    n, rng = count(3.0), np.random.default_rng(420)
    real = s.looped(eq(c.clip(316682)[count(3.5):], ('high', 500)), n, count(0.6))
    real = np.clip(real, *np.percentile(real, (0.05, 99.95)))
    fizz = s.ring_noise(n, {300: -40, 900: -12, 2500: -3, 5000: 0, 9000: -2, 16000: -12}, rng)
    t = np.arange(n) / SR
    fizz *= 1 + 0.35 * np.sin(TAU * 7 / 3 * t) * np.sin(TAU * 31 / 3 * t)
    sparks = np.zeros(n)
    for _ in range(170):
        m = count(rng.uniform(0.002, 0.012))
        x = eq(rng.normal(size=m), ('high', rng.uniform(1500, 6000))) * s.fall(np.arange(m) / SR, m / SR)
        s.ring_lay(sparks, s.level(x), rng.integers(n), rng.uniform(0.1, 1) ** 2)
    out = 0.8 * s.level(real) + 0.16 * fizz + 0.55 * sparks
    return even(s.ring_eq(out, ('high', 350), ('peak', 3200, 0.8, 3)), -25)


def firework(k):
    """A red barrel goes up: a thump, a crack, then a hundred small stars."""
    n, rng = count(2.5), np.random.default_rng(430 + k)
    t = np.arange(n) / SR
    out = np.zeros(n)
    boom = eq(c.clip((325666, 336011)[k]), ('high', 35))
    boom = s.level(boom[count((1.44, 0.0)[k]):])
    boom = boom[s.onset(boom, 0.25, 0.4):]
    lay(out, s.fade(boom[:count(1.6)], 0.0002, 0.4), 0, 0.8)
    f = line(n, (0, 170), (0.04, 80), (0.3, 46), bent=True)
    lay(out, np.sin(TAU * np.cumsum(f) / SR) * s.fall(t, 0.6), 0, 0.8)
    blast = rng.normal(size=n) * s.fall(t, 0.5)
    lay(out, s.level(s.sweep(blast, line(n, (0, 7000), (0.1, 2400), (0.6, 500), bent=True), 0.7, 'low')), 0, 0.6)
    lay(out, c.crack(rng, 0.03, 0.9), 0, 0.6)
    # crackle: a real one, and stars that pop one by one, more and more, then fewer
    stars = s.level(eq(c.clip((349804, 349797)[k])[count((3.42, 1.9)[k]):][:count(1.35)], ('high', 900)))
    lay(out, s.fade(stars, 0.05, 0.4), count(0.22), 0.55)
    when = 0.18 + rng.gamma(2.6, 0.26, 95)
    for at in when:
        m = count(rng.uniform(0.004, 0.016))
        x = eq(rng.normal(size=m), ('peak', rng.uniform(1600, 5200), 1.2, 12), ('high', 700)) * s.fall(np.arange(m) / SR, 0.7 * m / SR)
        lay(out, s.level(x), count(at), rng.uniform(0.06, 0.34) * (1 if at < 1.4 else 0.5))
    # some of them whistle away
    for _ in range(5):
        m = count(rng.uniform(0.18, 0.4))
        hz = line(m, (0, rng.uniform(2600, 3800)), (m / SR, rng.uniform(1300, 2100)),
                  bent=True) * (1 + 0.03 * np.sin(TAU * 27 * np.arange(m) / SR))
        lay(out, np.sin(TAU * np.cumsum(hz) / SR) * np.sin(np.pi * np.linspace(0, 1, m)) ** 0.6, count(rng.uniform(0.1, 0.7)),
            0.045)
    # the glazed walls ring
    lay(out, c.struck('plate', (520, 610)[k], 0.8, 0.8, rng, 0.8), 0, 0.12)
    return s.master(s.fade(c.tiled(out, 0.4, 1.3, 86 + k, 2.2, 250), 0.0002, 0.5), -13.5, shave=4)


def shards(k):
    """A few loose shards slide along and tinkle."""
    n, rng = count(1.0), np.random.default_rng(440 + k)
    out = np.zeros(n)
    real = c.bank('rubble', 'saucer', 'wineglass', 'shard')
    for _ in range(3 + k):
        lay(out, c.skid(rng.uniform(0.18, 0.42), rng.uniform(0.2, 0.7), rng, 500), count(rng.uniform(0, 0.35)),
            0.12 * rng.uniform(0.6, 1))
    # where one catches on a joint it hops
    hops = [(rng.uniform(0.0, 0.58), rng.uniform(0.08, 0.5), rng.uniform(0.01, 0.12),
             rng.uniform(0.3, 0.9)) for _ in range(7 + 2 * k)]
    lay(out, c.scatter(n, hops, rng, real, 0.85, 0.2), 0, 1.0)
    return s.master(s.fade(c.tiled(out, 0.16, 0.45, 88), 0.001, 0.2), -25, top=-8)


# ---- the player

def hurt(k):
    """A blow, a gasp of air pressed out, and china in one's ears."""
    n, rng = count(0.55), np.random.default_rng(450 + k)
    t = np.arange(n) / SR
    out = np.zeros(n)
    stomp = s.level(s.read(s.files(f'body/Samples/body/stomp_{"lr"[k]}_vl*_rr{1 + k}.wav')[-1], 1))
    lay(out, s.level(eq(stomp[s.onset(stomp):], ('high', 75), ('high', 75), ('low', 1400))), 0, 0.7)
    lay(out, c.thud((120, 104)[k], 0.16, rng, 0.8), 0, 0.8)
    slap = rng.normal(size=count(0.05)) * s.fall(s.clock(0.05), 0.04)
    for at, gain in (((0, 0.55),), ((0, 0.4), (0.055, 0.5)))[k]:
        lay(out, s.level(eq(slap, ('peak', (800, 1300)[k], 0.9, 8), ('low', (3000, 4500)[k]))), count(at), gain)
    # breath: noise through a throat
    puff = rng.normal(size=n) * line(n, *(((0, 0), (0.03, 1), (0.10, 0.5), (0.24, 0)),
                                          ((0, 0), (0.05, 0.3), (0.10, 1), (0.16, 0.7), (0.30, 0)))[k]) ** 1.3
    throat = s.sweep(puff, line(n, (0, 1150), (0.2, 620), bent=True),
                     4) + 0.5 * s.sweep(puff, line(n, (0, 2500), (0.2, 1700), bent=True), 5)
    lay(out, s.level(throat), count(0.012), 0.26)
    lay(out, c.struck('cup', (1870, 1660)[k], 0.45, 0.9, rng, 0.8), count(0.004), 0.17)
    lay(out, c.struck('plate', (610, 545)[k], 0.3, 0.6, rng, 0.25), 0, 0.28)
    return s.master(s.fade(eq(c.tiled(out, 0.12, 0.4, 89), ('lowshelf', 230, 0.7, -9), ('peak', 1100, 0.6, 3)), 0.0005, 0.15),
                    -17.5)


def down():
    """Down on both knees; the room goes far away, only the heart is near."""
    n, rng = count(2.6), np.random.default_rng(460)
    t = np.arange(n) / SR
    out = np.zeros(n)
    stomps = s.files('body/Samples/body/stomp_l_vl*_rr1.wav')
    for at, gain, hz in ((0.0, 0.8, 100), (0.17, 1.0, 84)):
        x = s.level(s.read(stomps[-1], 1))
        lay(out, s.level(eq(x[s.onset(x):], ('high', 60), ('high', 60), ('low', 1800))), count(at), 0.6 * gain)
        lay(out, c.thud(hz, 0.2, rng, 0.7), count(at), 0.8 * gain)
    cloth = s.level(eq(c.quiet(c.clip(389170)), ('high', 200)))
    lay(out, cloth, 0, 0.3)
    lay(out, c.bank('saucer')[4], count(0.2), 0.14)
    # what is left of the room: a chord that sinks and darkens
    sink = line(n, (0, 1.0), (0.3, 0.97), (2.4, 0.70), bent=True)
    hum = sum(g * np.sin(TAU * np.cumsum(hz * sink) / SR + p) for hz, g,
              p in ((220, 0.5, 0), (277.2, 0.32, 1), (329.6, 0.32, 2), (440, 0.2, 3), (659, 0.16, 4), (1318, 0.10, 5)))
    hum = hum + 0.35 * s.level(rng.normal(size=n))
    hum = s.sweep(hum, line(n, (0, 4200), (0.35, 1500), (1.2, 320), (2.6, 150), bent=True), 0.8, 'low')
    lay(out, s.level(hum) * line(n, (0, 0), (0.12, 1), (1.0, 0.7), (2.6, 0)), 0, 0.42)
    for at, gain in ((0.72, 0.9), (0.93, 0.6), (1.52, 0.75), (1.74, 0.45)):
        lay(out, c.thud(56, 0.2, rng, 0.5), count(at), gain * 0.75)
    return s.master(s.fade(eq(c.tiled(out, 0.15, 0.9, 91), ('low', 9000), ('lowshelf', 200, 0.7, -4)), 0.0005, 0.6), -17.5)


def heal():
    """A shimmer that climbs softly."""
    n, rng = count(1.7), np.random.default_rng(470)
    t = np.arange(n) / SR
    out = np.zeros(n)
    for k, midi in enumerate((69, 72, 76, 79, 81, 84, 88)):
        hz = s.midi_hz(midi)
        lay(out, bell(hz, 1.2, 1.2, 0.7) * s.ease(s.clock(1.2) / 0.012), count(0.075 * k), 0.30 + 0.05 * k)
    glass = s.read('vcsl/Idiophones/Friction Idiophones/Wine Glasses/Sustains/Fast/glass3_A#4_Fast_1_Main.wav', 1)[count(3.0):]
    glass = s.level(eq(glass, ('high', 500)))
    grow = line(n, (0, 0), (0.5, 1), (0.9, 0.8), (1.7, 0)) ** 1.2
    # the glass sings A#5: brought down to A and up to E
    for ratio, gain in ((2 ** (-1 / 12), 0.30), (2 ** (6 / 12), 0.22)):
        lay(out, s.respeed(glass[count(ratio):], ratio * line(n, (0, 0.985), (0.6, 1.0)), n) * grow, 0, gain)
    dust = np.zeros(n)
    for at in np.sort(rng.beta(2, 2.5, 46)) * 1.2:
        lay(dust, bell(s.midi_hz(rng.choice([93, 96, 98, 100, 103, 105, 108])) , 0.25, 0.22, 0.3), count(at), rng.uniform(0.1, 0.5))
    lay(out, dust, 0, 0.26)
    air = s.sweep(rng.normal(size=n), line(n, (0, 1800), (0.8, 7500), (1.7, 9000), bent=True), 1.5) * grow
    lay(out, s.level(air), 0, 0.08)
    return s.master(s.fade(c.tiled(out, 0.25, 1.1, 92), 0.004, 0.6), -21, top=-6)


def jump():
    """Cloth and a push off the tiles."""
    n, rng = count(0.34), np.random.default_rng(480)
    out = np.zeros(n)
    foot = s.level(s.read(s.files('body/Samples/body/stomp_r_vl*_rr2.wav')[0], 1))
    lay(out, eq(foot[s.onset(foot):], ('high', 120), ('low', 3000)), 0, 0.5)
    cloth = c.quiet(c.clip(389170))[count(0.135):]
    lay(out, s.fade(s.level(eq(cloth, ('high', 220))), 0.004, 0.1), 0, 0.7)
    air = s.sweep(rng.normal(size=n), line(n, (0, 500), (0.12, 1500), (0.3, 900), bent=True),
                  1.0) * line(n, (0, 0), (0.08, 1), (0.3, 0)) ** 1.5
    lay(out, s.level(air), 0, 0.3)
    return s.master(s.fade(c.tiled(out, 0.08, 0.3, 93), 0.001, 0.12), -28, top=-10)


def land(k):
    """Two boots on tiles."""
    n, rng = count(0.42), np.random.default_rng(490 + k)
    out = np.zeros(n)
    names = s.files('body/Samples/body/stomp_l_vl*_rr*.wav'), s.files('body/Samples/body/stomp_r_vl*_rr*.wav')
    for q, (at, gain) in enumerate(((0.0, 1.0), ((0.022, 0.034)[k], 0.75))):
        x = s.read(names[(q + k) % 2][-1 - 2 * k - q], 1)
        x = s.level(eq(x[s.onset(x):], ('high', 80), ('high', 80), ('low', 6000)))
        lay(out, x, count(at), 0.7 * gain)
        # the hard heel
        lay(out, eq(c.crack(rng, 0.012, 0.35), ('low', 4200)), count(at), 0.22 * gain)
    lay(out, c.thud((112, 98)[k], 0.09, rng), 0, 0.5)
    cloth = c.quiet(c.clip(389170))[count(0.14):]
    lay(out, s.fade(s.level(eq(cloth, ('high', 250))), 0.005, 0.1), count(0.02), 0.25)
    lay(out, eq(c.bank('saucer')[(7, 11)[k]][:count(0.06)], ('high', 700)), count(0.06), 0.06)
    return s.master(s.fade(eq(c.tiled(out, 0.14, 0.4, 94), ('lowshelf', 230, 0.7, -9), ('peak', 1300, 0.6, 3)), 0.0004, 0.12), -23,
                    top=-6)
