"""The china that has come alive: vase men, teapots and the Great Urn, as long as they are whole."""
import numpy as np

import china as c
import sound as s
from smashes import broken
from sound import SR, TAU, count, eq, lay, line


def jug(hz, breath, rng, q=28, air=0.25, over=0.12, wander=0.004):
    """Air across the mouth of a jar. `hz` and `breath` (0 to 1) change with time. The tone is noise that the hollow has picked its
    note out of, so it is never steady; a hard breath lets the next tone in and makes the air itself heard."""
    n = len(hz)
    hz = hz * (1 + wander * np.interp(np.arange(n), np.arange(0, n + 900, 900), rng.normal(size=n // 900 + 2)))
    puff = rng.normal(size=n) * breath
    tone = s.sweep(s.sweep(puff, hz, q), hz, q * 0.6)
    turn = TAU * np.cumsum(hz) / SR
    pure = (np.sin(turn) + 0.10 * np.sin(2 * turn + 0.7)) * breath ** 1.5
    # the air column pulls the tone along: noise and tone share one swell
    swell = s.follow(tone, 0.02, 0.05)
    pure *= swell / (swell.max() + 1e-9)
    higher = s.sweep(puff * breath, hz * 2.83, q * 0.8)
    hiss = eq(puff * breath, ('high', 1200), ('low', 7000))
    return s.level(tone) * 0.55 + 0.6 * s.level(pure) + over * s.level(higher) + air * 0.35 * s.level(hiss)


# ---- vase men

def step(k):
    """A small foot of china set down on a tile: the edge first, then the rest."""
    rng = np.random.default_rng(800 + k)
    out = np.zeros(count(0.22))
    foot = c.bank('small_lid', 'lid', 'saucer')
    first, then = foot[(3, 12, 21, 30)[k]], foot[(8, 17, 5, 26)[k]]
    for x, at, gain, ratio in ((first, 0.0, 0.55, 1.18), (then, (0.030, 0.024, 0.036, 0.028)[k], 1.0, 0.97 + 0.03 * k)):
        x = s.respeed(x, ratio, min(int(len(x) / ratio), count(0.16)))
        lay(out, eq(x, ('low', 9000), ('peak', 520, 1.0, 2)) * s.fall(np.arange(len(x)) / SR, 0.13), count(at), gain)
    lay(out, c.struck('cup', (720, 810, 760, 860)[k], 0.12, 0.35, rng, 0.07), count(0.028), 0.28)
    lay(out, c.thud(170, 0.05, rng, 0.3), count(0.028), 0.25)
    return s.master(s.fade(c.tiled(out, 0.14, 0.3, 50), 0.0003, 0.06), -27, top=-9)


def windup():
    """The cleaver is drawn back over a glazed shoulder: a scrape that climbs and stops short."""
    n, rng = count(0.47), np.random.default_rng(820)
    t = np.arange(n) / SR
    real = c.quiet(c.clip(398396), 1.2)[count(0.24):][:n]
    real = s.level(eq(real, ('high', 900)))
    # stick and slip: the edge catches on the glaze more and more often
    rate = line(n, (0, 95), (0.30, 260), (0.45, 520), bent=True)
    turn = np.cumsum(rate) / SR
    tick = np.diff(np.floor(turn + 0.12 * np.interp(np.arange(n), np.arange(0, n + 60, 60), rng.normal(size=n // 60 + 2))), prepend=0) > 0
    hit = tick * rng.uniform(0.5, 1, n) + 0.05 * rng.normal(size=n)
    f, g, _ = c.body('cup', 640, rng)
    wall = c.ring(hit, f, g, np.full(len(f), 0.02))
    # what one hears climbing is the free part of the blade
    blade = s.sweep(hit, line(n, (0, 1300), (0.45, 4600), bent=True), 9)
    grow = line(n, (0, 0.0), (0.06, 0.25), (0.36, 0.85), (0.44, 1.0), (0.455, 0.0), (0.47, 0))
    out = (0.7 * real + 0.45 * s.level(wall) + 0.75 * s.level(blade)) * grow
    lay(out, s.fade(c.bank('small_lid')[2][:count(0.05)], 0, 0.02), count(0.005), 0.18)
    return s.master(s.fade(c.tiled(out, 0.15, 0.35, 51), 0.002, 0.02), -20, top=-5)


def strike():
    """The cleaver comes down: a swish, then it claps on whatever is there."""
    n, rng = count(0.62), np.random.default_rng(830)
    out = np.zeros(n)
    swish = s.level(eq(c.clip(395265), ('high', 300)))[:count(0.35)]
    thin = s.level(eq(c.quiet(c.clip(389690))[count(0.38):count(0.68)], ('high', 1800)))
    lay(out, s.respeed(swish, 1.25, count(0.24)), 0, 0.42)
    lay(out, thin, count(0.005), 0.35)
    air = s.sweep(rng.normal(size=count(0.17)), line(count(0.17), (0, 700), (0.11, 3400), (0.17, 1500), bent=True), 2.2)
    lay(out, s.level(air) * np.sin(np.pi * np.linspace(0, 1, len(air)) ** 1.6) ** 2, 0, 0.55)
    hit = count(0.145)
    lay(out, broken(194684, 1.35, 0.09, 350), hit, 1.1)
    lay(out, c.crack(rng, 0.03, 0.8), hit, 0.7)
    lay(out, eq(c.struck('plate', 1240, 0.35, 1.0, rng, 0.25, 0.2), ('highshelf', 3000, 0.7, 6)), hit, 0.8)
    lay(out, c.struck('cup', 980, 0.2, 0.9, rng, 0.14), hit, 0.5)
    lay(out, c.bank('stack')[1], hit, 1.0)
    lay(out, c.thud(140, 0.07, rng), hit, 0.45)
    lay(out, c.bank('saucer')[0], hit + count(0.07), 0.14)
    return s.master(s.fade(c.tiled(out, 0.2, 0.45, 52), 0.002, 0.15), -16)


def tumble(k):
    """A tall vase falls head over heels: every time its mouth turns into the wind it whistles, and the wind grows."""
    n, rng = count(0.88), np.random.default_rng(840 + k)
    t = np.arange(n) / SR
    base, first, last, phase = ((610, 3.6, 6.4, 0.1), (735, 4.4, 7.6, 0.55), (520, 3.0, 5.6, 0.85))[k]
    turn = np.cumsum(line(n, (0, first), (0.8, last))) / SR + phase
    facing = (0.5 + 0.5 * np.cos(TAU * turn)) ** 1.4
    wind = line(n, (0, 0.35), (0.7, 1.0), (0.88, 1.0))
    # facing the wind the note is pushed up, turned away it sinks; all in all it falls
    hz = base * line(n, (0, 1.16), (0.8, 0.80), bent=True) * (1 + 0.075 * np.cos(TAU * turn - 0.6))
    out = jug(hz, wind * (0.14 + 0.86 * facing), rng, 24, 0.5, 0.18)
    # the real thing under it: someone blowing over a large bottle
    real = c.quiet(eq(c.clip(268586), ('high', 260)), 1.0)[count(0.95 + 0.6 * k):]
    ratio = hz / 480
    out += 0.45 * s.level(s.respeed(real, ratio, n)) * wind * (0.1 + 0.9 * facing)
    rush = s.sweep(rng.normal(size=n), 900 + 1500 * facing * wind, 0.8) * wind * (0.35 + 0.65 * facing)
    out += 0.16 * s.level(rush)
    rattle = c.bank('small_lid', 'saucer')
    for q in range(3):
        x = rattle[rng.integers(len(rattle))]
        lay(out, eq(x, ('high', 800)), count(rng.uniform(0.02, 0.6)), 0.07)
    env = line(n, (0, 0), (0.05, 0.8), (0.6, 1), (0.8, 0.9), (0.88, 0))
    return s.master(s.fade(c.tiled(out * env, 0.16, 0.5, 53), 0.01, 0.06), -19, top=-5)


def crack(k):
    """One hard crack: chipped, not broken."""
    n, rng = count(0.42), np.random.default_rng(860 + k)
    out = np.zeros(n)
    lay(out, broken((194682, 194684, 194685)[k], (1.05, 0.95, 1.12)[k], 0.065, 250), 0, 0.9)
    lay(out, c.crack(rng, 0.035, (1.0, 1.2, 0.85)[k]), 0, 0.7)
    lay(out, eq(c.struck('cup', (980, 1240, 820)[k], 0.2, 1.0, rng, 0.05), ('highshelf', 1800, 0.7, 7)), 0, 0.26)
    lay(out, c.thud(150, 0.05, rng), 0, 0.3)
    chips = [(rng.uniform(0.09, 0.17), rng.uniform(0.08, 0.2), 0.15, 0.5), (rng.uniform(0.12, 0.2), rng.uniform(0.05, 0.12), 0.2, 0.4)]
    lay(out, c.scatter(n, chips, rng, c.bank('rubble', 'saucer', 'shard'), 0.8, 0), 0, 0.5)
    return s.master(s.fade(eq(c.tiled(out, 0.16, 0.45, 54 + k, 1.4, 900), ('peak', 800, 0.9, -3)), 0.0002, 0.12), -18.5)


def rise():
    """Someone climbs out of a crate: straw, tissue paper, a knock or two of china on wood."""
    n, rng = count(1.25), np.random.default_rng(880)
    out = np.zeros(n)
    paper = c.quiet(c.clip(344433), 1.0)
    # three grabs, each harder than the one before
    for at, begin, seconds, gain in ((0.0, 8.05, 0.42, 0.55), (0.32, 12.9, 0.5, 0.8), (0.72, 1.0, 0.42, 0.65)):
        lay(out, s.fade(s.level(paper[count(begin):count(begin + seconds)]), 0.03, 0.12), count(at), gain)
    straw = c.quiet(eq(c.clip(319206), ('high', 350)), 1.6)
    straw = s.level(straw[count(0.95):count(1.6)])
    for at, ratio, gain in ((0.03, 1.1, 0.5), (0.38, 0.9, 0.7), (0.7, 1.25, 0.5)):
        lay(out, s.fade(s.respeed(straw, ratio, count(0.5)), 0.04, 0.12), count(at), gain)
    # dry stalks that snap
    for at in np.sort(rng.uniform(0.02, 1.0, 70)):
        x = eq(rng.normal(size=count(0.006)), ('peak', rng.uniform(1800, 6000), 2, 12)) * s.fall(s.clock(0.006), 0.004)
        lay(out, s.level(x), count(at), 0.16 * rng.uniform(0.2, 1))
    lids = c.bank('lid')
    lay(out, eq(lids[4], ('low', 6000)), count(0.36), 0.35)
    lay(out, lids[9], count(0.86), 0.42)
    lay(out, c.struck('jar', 520, 0.35, 0.4, rng, 0.3), count(0.86), 0.25)
    knock = s.level(c.clip(104000)[count(0.12):count(0.3)])
    lay(out, eq(knock, ('low', 2500)), count(0.36), 0.5)
    return s.master(s.fade(c.tiled(out, 0.14, 0.45, 57), 0.01, 0.2), -21, top=-5)


# ---- teapots

def teapot_loop():
    """A pot that simmers and purrs, its lid trembling. 3 s, a loop."""
    n, rng = count(3.0), np.random.default_rng(900)
    t = np.arange(n) / SR
    water = s.looped(eq(c.clip(171248)[count(2.0):], ('high', 120), ('low', 5000)), n, count(0.8))
    bubbles = s.looped(eq(c.clip(16584)[count(1.0):], ('high', 150), ('low', 4000)), n, count(0.8))
    # the purr: 24 soft puffs a second, a whole number of them in the loop
    puffs = np.zeros(n)
    many = 72
    for k in range(many):
        at = (k + rng.normal(0, 0.07)) * n / many
        x = s.sweep(rng.normal(size=count(0.05)), 260 + 60 * np.sin(TAU * k / 24), 3) * s.fall(s.clock(0.05), 0.045) * s.ease(s.clock(0.05) / 0.004)
        s.ring_lay(puffs, s.level(x), at, 0.75 + 0.25 * np.sin(TAU * k / 36))
    lids = c.bank('small_lid')
    lid = np.zeros(n)
    at = 0.0
    for burst in (0.22, 0.95, 1.38, 2.1, 2.62):
        for k in range(rng.integers(3, 7)):
            x = eq(lids[(1, 2, 7, 8)[k % 4]][:count(0.06)], ('high', 1100))
            s.ring_lay(lid, s.fade(x, 0, 0.02), count(burst + 0.052 * k + rng.normal(0, 0.004)), rng.uniform(0.3, 1) * 0.86 ** k)
    steam = s.ring_eq(rng.normal(size=n), ('high', 3000), ('low', 9000)) * (0.75 + 0.25 * np.sin(TAU * t / 1.5) ** 2)
    out = 0.55 * s.level(water) + 0.35 * s.level(bubbles) + 0.55 * s.level(puffs) + 0.30 * lid + 0.10 * s.level(steam)
    # small and hollow: the pot's own note
    out = out + 0.5 * s.ring_eq(out, ('band', 430, 4.0)) + 0.3 * s.ring_eq(out, ('band', 980, 5.0))
    return even(s.ring_eq(out, ('high', 110)), -27)


def even(x, loud, top=-6.0):
    """A loop at its loudness; its peaks are only rounded, since a gain that moves would be heard at the join."""
    for _ in range(6):
        x = db_to(x, loud)
        x = s.db(top) * np.tanh(x / s.db(top))
    return x


def db_to(x, loud):
    return x * s.db(loud - s.loudness(np.concatenate([x, x])))


def whistle():
    """The kettle boils over: a whistle that climbs, then the shot comes."""
    n, rng = count(0.56), np.random.default_rng(910)
    real = eq(c.quiet(c.clip(265017), 1.0), ('high', 900))[count(13.0):]
    # the recording holds its note there; it is played faster and faster
    climb = line(n, (0, 0.46), (0.12, 0.62), (0.36, 0.93), (0.56, 1.04), bent=True)
    x = s.level(s.respeed(real, climb * (1 + 0.012 * np.sin(TAU * 19 * np.arange(n) / SR)), n))
    hz = 4000 * climb
    turn = TAU * np.cumsum(hz) / SR
    x += 0.30 * np.sin(turn) + 0.10 * np.sin(turn * 0.5012)
    hiss = s.sweep(rng.normal(size=n), np.minimum(hz * 1.5, 9000), 1.2)
    x += 0.35 * s.level(hiss) * line(n, (0, 1.0), (0.2, 0.7), (0.56, 0.5))
    grow = line(n, (0, 0), (0.03, 0.22), (0.2, 0.5), (0.45, 1), (0.53, 1), (0.56, 0))
    lids = c.bank('small_lid')
    out = 0.8 * x * grow
    for k in range(7):
        lay(out, s.fade(eq(lids[(1, 2, 7, 8)[k % 4]][:count(0.05)], ('high', 900)), 0, 0.02), count(0.02 + 0.065 * k), 0.16 + 0.035 * k)
    return s.master(s.fade(c.tiled(out, 0.12, 0.4, 58), 0.004, 0.02), -19, top=-6)


def bubble(hz, seconds, rise=0.35):
    """One drop or bubble: a tone that climbs as the water closes over it."""
    t = s.clock(seconds)
    f = hz * (1 + rise * (t / seconds) ** 1.5)
    return np.sin(TAU * np.cumsum(f) / SR) * s.fall(t, seconds) * s.ease(t / 0.002)


def spit(k):
    """A hot mouthful leaves the spout: pft-thoop, and it is wet."""
    n, rng = count(0.36), np.random.default_rng(920 + k)
    t = np.arange(n) / SR
    out = np.zeros(n)
    puff = s.sweep(rng.normal(size=n), line(n, (0, 2600 - 300 * k), (0.05, 900), (0.2, 420), bent=True), 1.4) * s.fall(t, 0.15) * s.ease(t / 0.004)
    lay(out, s.level(puff), 0, 0.6)
    f = line(n, (0, (640, 560)[k]), (0.035, 330), (0.12, 170), (0.3, 120), bent=True)
    lay(out, np.sin(TAU * np.cumsum(f) / SR) * s.fall(t, 0.17) * s.ease(t / 0.002), 0, 0.75)
    lay(out, c.struck('cup', (900, 1020)[k], 0.1, 0.3, rng, 0.2), 0, 0.25)
    wet = s.level(eq(c.clip(209576), ('high', 200)))
    lay(out, s.fade(wet[count((0.115, 0.945)[k]):][:count(0.12)], 0.002, 0.04), count(0.012), 0.55)
    for _ in range(9):
        lay(out, bubble(rng.uniform(700, 2600), rng.uniform(0.012, 0.035)), count(0.02 + rng.exponential(0.05)), rng.uniform(0.05, 0.2))
    return s.master(s.fade(c.tiled(out, 0.12, 0.35, 59), 0.0008, 0.1), -17.5)


def scald(k):
    """Boiling tea lands on tiles."""
    n, rng = count(0.95), np.random.default_rng(930 + k)
    out = np.zeros(n)
    splat = s.level(eq(c.clip((402402, 361030)[k])[count((0.02, 0.0)[k]):], ('high', 160)))
    lay(out, s.fade(splat, 0.001, 0.1), 0, 0.75)
    lay(out, c.thud(180, 0.06, rng), 0, 0.35)
    for _ in range(22):
        lay(out, bubble(rng.uniform(900, 4200), rng.uniform(0.008, 0.03)), count(rng.exponential(0.09)), rng.uniform(0.04, 0.17))
    hiss = c.clip((405753, 334674)[k])
    hiss = eq(hiss[s.onset(hiss, 0.2, 2.5):], ('high', 700), ('highshelf', 5000, 0.7, 3))[:n]
    hiss = s.level(np.clip(hiss, *(np.percentile(np.abs(hiss), 99.7) * np.array([-1, 1]))))
    t = np.arange(len(hiss)) / SR
    lay(out, hiss * s.ease(t / 0.05) * s.fall(t, 1.7), count(0.01), 0.75)
    return s.master(s.fade(c.tiled(out, 0.12, 0.4, 60), 0.0004, 0.3), -19)


# ---- the Great Urn

def urn_step(k):
    """Half a ton of china sets a foot down."""
    n, rng = count(0.95), np.random.default_rng(950 + k)
    out = np.zeros(n)
    lay(out, c.thud((58, 52)[k], 0.42, rng, 0.9), 0, 0.85)
    lay(out, c.thud((104, 93)[k], 0.16, rng, 0.4), 0, 0.45)
    lay(out, c.struck('jar', (172, 158)[k], 0.8, 0.25, np.random.default_rng(5), 0.38), 0, 0.75)
    lay(out, eq(c.struck('jar', (415, 380)[k], 0.4, 0.8, rng, 0.3), ('highshelf', 1500, 0.7, 5)), count(0.004), 0.55)
    real = s.level(eq(c.clip(339675)[count((0.225, 1.0)[k]):][:count(0.3)], ('high', 70)))
    lay(out, s.fade(s.respeed(real, 0.62, count(0.42)), 0.001, 0.1), 0, 0.75)
    plate = c.bank('stack', 'plates')
    x = plate[(1, 11)[k]]
    lay(out, eq(s.respeed(x, 0.62, int(len(x) / 0.62)), ('high', 300), ('highshelf', 2500, 0.7, 5)), count(0.003), 0.9)
    lay(out, broken(172000, 0.6, 0.07, 250), 0, 0.5)
    # sand under the foot
    grit = s.level(eq(s.read('vsco/Miscellania Raw/Misc 1/brick_scrape.wav', 1), ('high', 500)))
    lay(out, s.fade(grit[count(0.3 + 0.4 * k):][:count(0.16)], 0.01, 0.1), count(0.02), 0.26)
    return s.master(s.fade(c.tiled(out, 0.3, 0.9, 61, 2.0, 180), 0.0004, 0.3), -16)


def urn_roar():
    """A jar as large as a room is blown over: many tones that do not agree, and something in it that means it."""
    n, rng = count(1.95), np.random.default_rng(960)
    t = np.arange(n) / SR
    out = np.zeros(n)
    breath = line(n, (0, 0), (0.10, 0.45), (0.42, 1.0), (1.15, 0.95), (1.6, 0.35), (1.95, 0.0)) ** 1.2
    # up a third, then down below where it began, and shaking at 23 times a second
    bend = line(n, (0, 0.80), (0.38, 1.10), (0.9, 1.0), (1.5, 0.72), (1.95, 0.62), bent=True)
    growl = 1 - 0.45 * breath * (0.5 + 0.5 * np.sin(TAU * np.cumsum(line(n, (0, 17), (0.5, 27), (1.6, 19))) / SR)) ** 2
    for hz, gain in ((66, 0.9), (98.5, 1.0), (139, 0.75), (186, 0.8), (233, 0.5), (349, 0.38), (523, 0.20)):
        late = rng.uniform(0, 0.05)
        own = np.interp(t - late, t, breath) * (0.8 + 0.2 * np.sin(TAU * rng.uniform(3, 7) * t + rng.uniform(0, 6)))
        lay(out, jug(hz * bend ** rng.uniform(0.85, 1.15), own, rng, 16, 0.3, 0.25, 0.01) * own, 0, 0.30 * gain)
    out *= growl
    # a long wooden tube that someone howls through lends it a throat
    for number, ratio, begin, gain in ((275293, 0.92, 0.42, 0.55), (275295, 0.66, 0.32, 0.45)):
        x = eq(c.clip(number)[count(begin):], ('high', 70), ('peak', 900, 0.8, 5))
        lay(out, s.level(s.respeed(x, ratio * bend, n)) * breath, 0, gain)
    mouth = line(n, (0, 300), (0.42, 820), (1.0, 640), (1.7, 260), bent=True)
    out = out + 0.9 * s.sweep(out, mouth, 2.5) + 0.35 * s.sweep(out, mouth * 2.6, 3.0)
    wind = s.sweep(rng.normal(size=n), mouth * 2.2, 0.9)
    out = s.level(out) + 0.16 * s.level(wind) * breath
    out = s.bend(1.3 * out, 1.5, 0.15, 2)
    lids = c.bank('stack', 'lid')
    for k in range(16):
        x = lids[rng.integers(len(lids))]
        x = s.respeed(x, 0.62, int(len(x) / 0.62))
        lay(out, eq(x, ('high', 400)), count(0.22 + 0.055 * k + rng.normal(0, 0.008)), 0.07 * rng.uniform(0.4, 1))
    return s.master(s.fade(c.tiled(out, 0.35, 1.2, 62, 2.4, 180), 0.02, 0.35), -14.5)


def urn_slam():
    """It throws itself on the floor. The tiles do not like it."""
    n, rng = count(1.5), np.random.default_rng(970)
    out = np.zeros(n)
    lay(out, c.thud(48, 0.7, rng, 1.3), 0, 0.85)
    lay(out, c.thud(82, 0.25, rng, 0.8), 0, 0.6)
    lay(out, c.struck('jar', 148, 1.0, 0.5, np.random.default_rng(5), 0.5), 0, 0.8)
    lay(out, c.struck('jar', 262, 0.7, 0.6, rng, 0.4), count(0.003), 0.4)
    lay(out, broken(172000, 0.52, 0.5, 80), 0, 0.7)
    lay(out, s.respeed(c.bank('plates')[4], 0.5, count(0.7)), 0, 0.4)
    lay(out, c.crack(rng, 0.05, 0.6), 0, 0.5)
    boom = s.level(eq(s.read('vcsl/Membranophones/Struck Membranophones/Bass Drum 1/BDrumNew_hit_v7_rr1_Sum.wav', 1), ('low', 900)))
    lay(out, boom[s.onset(boom):][:count(0.9)] * s.fall(s.clock(0.9), 0.8), 0, 0.7)
    tiles = [(0.02 + rng.exponential(0.12), rng.uniform(0.2, 1.4), rng.uniform(0.05, 0.6), rng.uniform(0.3, 0.7)) for _ in range(26)]
    lay(out, c.scatter(n, tiles, rng, c.bank('rubble', 'saucer', 'stack'), 0.7, 0.3), 0, 0.42)
    return s.master(s.fade(c.tiled(out, 0.32, 1.0, 63, 2.2, 180), 0.0003, 0.4), -13.5, shave=4)
