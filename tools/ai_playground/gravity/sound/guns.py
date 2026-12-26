"""The three guns, all brass and china: Pulse, Orb and Tether."""
import numpy as np

import china as c
import sound as s
from smashes import broken
from foes import bubble, even
from sound import SR, TAU, count, eq, lay, line

ZITHER = 'vcsl/Chordophones/Zithers/Dan Tranh/'


def string(name, begin=0.0):
    x = s.read(ZITHER + name, 1)[count(begin):]
    return s.level(x[s.onset(x, 0.1, 0.6):])


def pulse(k):
    """A cup flicked by a spark: a click, a bright ping, a drop of current that falls three octaves in a blink."""
    n, rng = count(0.34), np.random.default_rng(100 + k)
    t = np.arange(n) / SR
    up = (1.0, 1.045, 0.962)[k]
    out = np.zeros(n)
    f = up * line(n, (0, 7200), (0.012, 3300), (0.05, 980), (0.11, 420), bent=True)
    turn = TAU * np.cumsum(f) / SR
    arc = np.sin(turn + 2.2 * np.exp(-t / 0.03) * np.sin(turn * 1.503))
    lay(out, arc * s.fall(t, 0.085) * s.ease(t / 0.0004), 0, 0.52)
    # the cup: a real one, played higher, and a computed one a fifth above
    cup = c.bank('cup_d')[(0, 3, 4)[k]]
    lay(out, s.respeed(cup, 1.28 * up, n) * s.fall(t, 0.34), 0, 0.90)
    lay(out, c.struck('cup', 2480 * up, 0.28, 1.0, rng, 0.6, 0.2), 0, 0.58)
    crackle = (rng.uniform(size=n) < 0.02 * np.exp(-t / 0.022)) * rng.normal(size=n)
    lay(out, s.level(eq(crackle, ('high', 2500), ('low', 12000))), 0, 0.30)
    lay(out, c.crack(rng, 0.012, 1.5), 0, 0.38)
    # a small push of air, so that it is a gun
    lay(out, np.sin(TAU * np.cumsum(line(n, (0, 330), (0.03, 120), (0.1, 80), bent=True)) / SR) * s.fall(t, 0.06), 0, 0.36)
    return s.master(s.fade(c.tiled(out, 0.08, 0.35, 70, 1.4, 900), 0.0002, 0.1), -19)


def pulse_hit(k):
    """A chip off a glazed wall."""
    n, rng = count(0.32), np.random.default_rng(110 + k)
    out = np.zeros(n)
    real = c.bank('cup_c', 'wineglass', 'saucer')
    x = real[(1, 22, 32)[k]]
    ratio = (1.12, 1.7, 1.9)[k]
    lay(out, s.respeed(x, ratio, min(count(0.18), int(len(x) / ratio))), 0, 0.8)
    lay(out, broken((194682, 194683, 194684)[k], 1.6, 0.022, 900), 0, 0.6)
    lay(out, c.struck('cup', (1750, 2050, 1500)[k], 0.12, 1.0, rng, 0.14), 0, 0.35)
    chips = [(0.012 + rng.exponential(0.035), rng.uniform(0.04, 0.10), 0.12, rng.uniform(0.3, 0.6)) for _ in range(5)]
    lay(out, c.scatter(n, chips, rng, c.bank('shard', 'wineglass', 'rubble'), 0.6, 0), 0, 0.9)
    return s.master(s.fade(c.tiled(out, 0.12, 0.35, 71), 0.0002, 0.1), -23, top=-4)


# ---- orb

def wet(n, rng, first=900, last=300, much=1.0):
    """Something that lets go of something else: bubbles, and a mouthful of noise with a moving vowel."""
    out = np.zeros(n)
    x = rng.normal(size=n) * (rng.uniform(size=n) < 0.10)
    a = s.sweep(x, line(n, (0, first), (n / SR, last), bent=True), 7)
    b = s.sweep(x, line(n, (0, first * 2.7), (n / SR, last * 4.4), bent=True), 9)
    out += s.level(a) + 0.6 * s.level(b)
    for _ in range(int(14 * much)):
        lay(out, bubble(rng.uniform(320, 1500), rng.uniform(0.015, 0.05), 0.5), count(rng.uniform(0, 0.7) * n / SR),
            rng.uniform(0.1, 0.4))
    return s.level(out)


def orb():
    """Thoomp: a jar of glue leaves a brass pipe."""
    n, rng = count(0.62), np.random.default_rng(120)
    t = np.arange(n) / SR
    f = line(n, (0, 250), (0.03, 150), (0.12, 82), (0.35, 58), bent=True)
    turn = TAU * np.cumsum(f) / SR
    out = 1.0 * (np.sin(turn) + 0.22 * np.sin(2 * turn) + 0.1 * np.sin(3 * turn)) * s.fall(t, 0.34) * s.ease(t / 0.003)
    puff = rng.normal(size=n) * s.ease(t / 0.005) * s.fall(t, 0.22)
    out += 0.55 * s.level(s.sweep(puff, line(n, (0, 1300), (0.05, 620), (0.25, 260), bent=True), 1.6))
    # the pipe: brass, open at one end
    out += 0.28 * s.level(c.ring(puff, np.array([212, 640, 1065, 1490, 1930.0]), 0.7 ** np.arange(5), np.full(5, 0.12)))
    lay(out, wet(count(0.2), rng, 1100, 420) * s.fall(s.clock(0.2), 0.16), count(0.004), 0.38)
    glass = s.level(s.fade(c.bank('cup_b')[0], 0, 0.1))
    lay(out, s.respeed(glass, 0.62, count(0.45)) * s.fall(s.clock(0.45), 0.35), count(0.01), 0.16)
    lay(out, c.bank('small_lid')[6][:count(0.08)], 0, 0.25)
    return s.master(s.fade(eq(c.tiled(out, 0.16, 0.45, 72), ('lowshelf', 230, 0.7, -6), ('peak', 800, 0.7, 3)), 0.0005, 0.15), -17)


def orb_burst():
    """A big soft boom of glue. The glass skin sings after it."""
    n, rng = count(1.75), np.random.default_rng(140)
    t = np.arange(n) / SR
    out = np.zeros(n)
    f = line(n, (0, 145), (0.05, 82), (0.3, 50), (1.0, 40), bent=True)
    lay(out, np.sin(TAU * np.cumsum(f) / SR) * s.fall(t, 0.75) * s.ease(t / 0.005), 0, 0.95)
    drum = s.level(s.read('vcsl/Membranophones/Struck Membranophones/Bass Drum 1/BDrumNew_hit_v7_rr2_Sum.wav', 1))
    drum = drum[s.onset(drum):][:count(1.0)]
    lay(out, eq(drum, ('low', 700)) * s.fall(np.arange(len(drum)) / SR, 0.7), 0, 0.6)
    blast = rng.normal(size=n) * s.ease(t / 0.008) * s.fall(t, 0.55)
    lay(out, s.level(s.sweep(blast, line(n, (0, 2600), (0.08, 1100), (0.5, 280), bent=True), 0.8, 'low')), 0, 0.75)
    splat = s.level(eq(c.clip(361030), ('high', 90)))
    lay(out, splat, 0, 0.55)
    lay(out, s.respeed(s.level(eq(c.clip(402402), ('high', 150))), 0.75, count(0.6)), count(0.03), 0.5)
    lay(out, wet(count(0.7), rng, 1300, 300, 3) * s.fall(s.clock(0.7), 0.8), count(0.03), 0.38)
    # drops that come down
    for _ in range(30):
        at = 0.1 + rng.exponential(0.25)
        lay(out, bubble(rng.uniform(500, 2400), rng.uniform(0.012, 0.045), 0.6), count(at), 0.13 * rng.uniform(0.3, 1))
    # the ring: a wine glass and three computed bowls that agree with it
    glass = s.read('vcsl/Idiophones/Friction Idiophones/Wine Glasses/Sustains/Fast/glass2_F#4_Fast_1_Main.wav', 1)[count(3.0):]
    sung = s.level(s.respeed(eq(glass, ('high', 400)), 1.335, n)) * s.ease(t / 0.05) * s.fall(t, 1.7)
    ring = sung * 0.5
    for hz, gain, long in ((988, 0.5, 1.3), (1481, 0.35, 1.1), (2489, 0.25, 0.8), (3951, 0.12, 0.5)):
        for off in (1.0, 1.0031):
            ring += gain * 0.5 * np.sin(TAU * hz * off * t + rng.uniform(0, 6)) * s.fall(t, long) * s.ease(t / 0.004)
    lay(out, ring, 0, 0.40)
    lay(out, broken(204185, 0.9, 0.5, 1200), count(0.004), 0.30)
    return s.master(s.fade(c.tiled(out, 0.25, 0.9, 74, 2.0, 200), 0.0005, 0.5), -14.5)


def orb_ready():
    """A new jar slides in: glup, tick, and a small light goes on."""
    n, rng = count(0.62), np.random.default_rng(150)
    out = np.zeros(n)
    for at, hz, gain in ((0.0, 260, 0.8), (0.085, 350, 1.0)):
        lay(out, bubble(hz, 0.085, 0.9) + 0.25 * bubble(2 * hz, 0.085, 0.9), count(at), gain)
    lay(out, wet(count(0.12), rng, 600, 900, 0.5), count(0.05), 0.25)
    lay(out, c.bank('small_lid')[7][:count(0.09)], count(0.19), 0.5)
    lay(out, s.respeed(c.bank('cup_d')[1], 0.94, count(0.4)) * s.fall(s.clock(0.4), 0.4), count(0.195), 0.55)
    return s.master(s.fade(c.tiled(out, 0.12, 0.4, 75), 0.001, 0.2), -23, top=-6)


# ---- tether

@s.njit(cache=True)
def _string(hit, hz, keep, dark):
    """A plucked string whose length may change while it rings: a delay that is read between its samples."""
    size = 4096
    line_ = np.zeros(size)
    out = np.empty(len(hit))
    last = 0.0
    for i in range(len(hit)):
        far = 44100 / hz[i] - dark
        at = i - far
        k = int(np.floor(at))
        r = at - k
        a, b, c_, d = (line_[(k - 1) % size], line_[k % size], line_[(k + 1) % size], line_[(k + 2) % size])
        v = b + 0.5 * r * (c_ - a + r * (2 * a - 5 * b + 4 * c_ - d + r * (3 * (b - c_) + d - a)))
        last = (1 - dark) * v + dark * last
        line_[i % size] = hit[i] + keep * last
        out[i] = line_[i % size]
    return out


def gold(n, hz, rng, keep=0.995, dark=0.25, soft=0.002):
    """The gold thread: a computed string, plucked near its end."""
    hit = np.zeros(n)
    m = max(8, int(SR / hz[0]))
    hit[:m] = rng.uniform(-1, 1, m)
    hit = hit - np.concatenate([np.zeros(m // 7), hit])[:n]
    return s.level(eq(_string(hit, np.ascontiguousarray(hz, float), keep, dark), ('high', 60)))


def tether_take():
    """The thread flies out, takes hold and is pulled tight."""
    n, rng = count(0.72), np.random.default_rng(160)
    out = np.zeros(n)
    # it runs over the windings of its reel, faster and faster
    m = count(0.17)
    turn = np.cumsum(line(m, (0, 70), (0.17, 900), bent=True)) / SR
    tick = np.maximum(np.sin(TAU * turn), 0) ** 8 * rng.normal(1, 0.3, m) + 0.05 * rng.normal(size=m)
    zip_ = s.sweep(tick, line(m, (0, 900), (0.17, 6200), bent=True), 2.5) * line(m, (0, 0.25), (0.14, 1), (0.17, 0.4))
    lay(out, s.level(zip_), 0, 0.6)
    rush = s.sweep(rng.normal(size=m), line(m, (0, 1200), (0.17, 7000), bent=True), 1.5) * line(m, (0, 0.1), (0.15, 1), (0.17, 0))
    lay(out, s.level(rush), 0, 0.25)
    # tight: the note climbs until the thread holds
    w = n - m
    hz = line(w, (0, 330), (0.05, 700), (0.10, 880), (0.5, 880),
              bent=True) * (1 + 0.012 * np.sin(TAU * 24 * np.arange(w) / SR) * np.exp(-np.arange(w) / SR / 0.12))
    lay(out, gold(w, hz, rng, 0.992, 0.12), m, 0.65)
    lay(out, s.respeed(string('Normal/F#4_ff_1.wav'), 1.19, w) * s.fall(np.arange(w) / SR, 0.5), m + count(0.02), 0.55)
    bell = s.level(eq(s.read('vcsl/Idiophones/Struck Idiophones/Hand Bells, Nepalese/HB_2.wav', 1), ('high', 500)))
    lay(out, bell[s.onset(bell):][:count(0.5)] * s.fall(s.clock(0.5), 0.45), m + count(0.045), 0.22)
    lay(out, c.crack(rng, 0.012, 1.3), m, 0.3)
    return s.master(s.fade(c.tiled(out, 0.14, 0.45, 76), 0.002, 0.2), -19, top=-4)


def tether_loop():
    """The thread hums as long as it holds something. 3 s, a loop: every one of its tones fits into it a whole number of times."""
    n, rng = count(3.0), np.random.default_rng(170)
    t = np.arange(n) / SR
    whole = lambda hz: round(hz * 3) / 3
    out = np.zeros(n)
    for hz, gain in ((220.0, 1.0), (330.0, 0.42)):
        for k in range(1, 15):
            for off in (-0.33, 0.0, 0.34):
                size = gain * (0.9 if off == 0 else 0.45) / k ** 1.05 * (0.5 if k % 5 == 0 else 1)
                slow = 1 + 0.35 * np.sin(TAU * whole(0.34 * (1 + k % 4)) * t + rng.uniform(0, 6))
                out += size * slow * np.sin(TAU * whole(k * hz * (1 + 0.00025 * k * k) + off * (1 + 0.6 * k)) * t + rng.uniform(0, 6))
    # something drawn over it, like a bow
    bow = s.ring_noise(n, {80: -60, 400: -20, 1500: -4, 4000: 0, 9000: -8, 16000: -40}, rng)
    bow *= 0.55 + 0.45 * np.sin(TAU * whole(220) * t) ** 3
    out = s.level(out) + 0.05 * bow
    glint = np.zeros(n)
    for k in range(9):
        x = np.sin(TAU * rng.choice([1760, 2640, 3520, 3960, 5280])
                   * s.clock(0.25)) * s.fall(s.clock(0.25), 0.22) * s.ease(s.clock(0.25) / 0.01)
        s.ring_lay(glint, x, count(rng.uniform(0, 3)), rng.uniform(0.3, 1))
    out = s.ring_eq(out + 0.05 * glint, ('high', 120), ('peak', 900, 0.8, 4), ('highshelf', 5000, 0.7, -4))
    return even(out, -25)


def tether_throw():
    """The thread lets go: twang, and whatever hung on it is gone."""
    n, rng = count(0.85), np.random.default_rng(180)
    t = np.arange(n) / SR
    out = np.zeros(n)
    hz = line(n, (0, 520), (0.02, 330), (0.09, 226), (0.5, 208), bent=True) * (1 + 0.05 * np.sin(TAU * 17 * t) * np.exp(-t / 0.16))
    lay(out, gold(n, hz, rng, 0.992, 0.2), 0, 0.85)
    real = string('Normal/B1_ff_1.wav')
    lay(out, s.respeed(real, 1.68 * line(n, (0, 1.9), (0.08, 1.0), (0.5, 0.93), bent=True), n) * s.fall(t, 0.6), 0, 0.7)
    swing = s.level(eq(c.clip(395265), ('high', 200)))
    lay(out, s.respeed(swing, 0.95, count(0.5)), count(0.01), 0.42)
    rush = rng.normal(size=n) * line(n, (0, 0), (0.09, 1), (0.22, 0.6), (0.6, 0)) ** 1.5
    lay(out, s.level(s.sweep(rush, line(n, (0, 600), (0.1, 3000), (0.6, 500), bent=True), 1.1)), 0, 0.62)
    lay(out, c.crack(rng, 0.010, 1.2), 0, 0.4)
    lay(out, c.thud(95, 0.13, rng), 0, 0.45)
    return s.master(s.fade(c.tiled(out, 0.16, 0.5, 77), 0.0004, 0.2), -17)


def tether_miss():
    """The thread catches nothing and flops back."""
    n, rng = count(0.42), np.random.default_rng(190)
    t = np.arange(n) / SR
    out = np.zeros(n)
    m = count(0.11)
    air = s.sweep(rng.normal(size=m), line(m, (0, 1500), (0.06, 5200), (0.11, 2200), bent=True),
                  1.6) * np.sin(np.pi * np.linspace(0, 1, m)) ** 1.5
    lay(out, s.level(air), 0, 0.6)
    hz = line(n, (0, 260), (0.1, 150), (0.3, 92), bent=True)
    slack = gold(n, hz, rng, 0.965, 0.45)
    lay(out, slack * s.fall(t, 0.26), count(0.06), 0.8)
    for at in (0.105, 0.155, 0.19, 0.215):
        lay(out, eq(c.crack(rng, 0.008, 1.0), ('high', 1200)), count(at), 0.20)
    return s.master(s.fade(c.tiled(out, 0.12, 0.35, 78), 0.002, 0.12), -23, top=-5)


# ---- taking a gun out

def click(rng, hz=2600, long=0.05, damp=1.0):
    """Brass on brass, small."""
    f = hz * np.array([1, 1.51, 2.09, 2.74, 3.33, 4.1]) * rng.uniform(0.97, 1.03, 6)
    return s.level(c.ring(c.tap(count(long), 0.9, rng, 0.8), f, 0.8 ** np.arange(6), 0.035 * damp * (hz / f) ** 0.5))


def draw(k):
    """Pulse: slide and two quick clicks with a cup's ring. Orb: a crank and a heavy catch. Tether: the reel ticks and stops."""
    n, rng = count(0.5), np.random.default_rng(200 + k)
    out = np.zeros(n)
    cloth = c.quiet(c.clip(389170))[count(0.12):count(0.36)]
    lay(out, s.fade(s.level(eq(cloth, ('high', 250))), 0.01, 0.08), 0, 0.22)
    if k == 0:
        lay(out, click(rng, 3100), count(0.045), 0.6)
        slide = s.sweep(rng.normal(size=count(0.07)), 5200, 2.0) * np.linspace(0.3, 1, count(0.07))
        lay(out, s.level(slide), count(0.055), 0.16)
        lay(out, click(rng, 2300, 0.08, 1.5), count(0.13), 1.0)
        lay(out, s.respeed(c.bank('cup_c')[2], 1.0, count(0.3)) * s.fall(s.clock(0.3), 0.25), count(0.132), 0.32)
    elif k == 1:
        for q in range(4):
            lay(out, click(rng, 1500 + 60 * q, 0.03), count(0.03 + 0.034 * q), 0.4 + 0.06 * q)
        lay(out, click(rng, 980, 0.12, 2.2), count(0.185), 1.0)
        lay(out, c.thud(150, 0.07, rng), count(0.185), 0.6)
        lay(out, bubble(300, 0.07, 0.7), count(0.22), 0.4)
        lay(out, c.bank('small_lid')[4][:count(0.06)], count(0.187), 0.4)
    else:
        t, step_ = 0.02, 0.034
        while step_ > 0.009:
            lay(out, click(rng, 3700, 0.02, 0.6), count(t), 0.35 + 0.2 * (0.034 - step_) / 0.025)
            t += step_
            step_ *= 0.86
        lay(out, click(rng, 2700, 0.06, 1.4), count(t + 0.02), 0.8)
        lay(out, s.respeed(string('Normal/B3_mf_1.wav'), 1.89, count(0.28)) * s.fall(s.clock(0.28), 0.24), count(t + 0.02), 0.4)
    return s.master(s.fade(c.tiled(out, 0.10, 0.3, 79), 0.001, 0.12), -24, top=-6)
