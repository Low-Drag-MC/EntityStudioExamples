"""The machine: coins, the motors of carriage, cable and fingers, the cabinet. Mono; variant k of each."""
import numpy as np

import clutch
import sound as s
import things as h
from sound import SR, TAU, count, db, ease, eq, fall


def _rng(name, k=0):
    return np.random.default_rng([ord(c) for c in name] + [k])


# ---- coins

def coin(k):
    """A coin at the lip of the slot, down the chute, and the machine wakes: a click and two small lamps."""
    at, long, speed = ((0.390, 0.41, 0.94), (2.750, 0.43, 0.98), (5.140, 0.42, 0.96))[k]
    chute = h.cut(185045, at, long, speed, ('high', 330), ('high', 330), ('highshelf', 4500, 0.7, -7), ('low', 11000), still=True, tail=0.15)
    lip = h.cut(349277, 0.10, 0.12, (0.80, 0.86, 0.75)[k], ('high', 700), ('low', 5500), dies=0.10)
    wake = h.cut(249931, (0.71, 1.07, 0.71)[k], 0.07, (0.80, 0.74, 0.90)[k], ('high', 250), ('low', 6500), dies=0.07)
    lamps = h.mixed(0.22, (h.lamp(0.10, 82, 0.10), 0, -3), (h.lamp(0.16, 87, 0.16), 0.055, 0))
    return h.mixed(0.72, (lip, 0, -7), (chute, 0.045, 0), (wake, 0.475, -2), (lamps, 0.485, -13))


def pays(k):
    """A few coins into the tray of felt and tin."""
    rng = _rng('pays', k)
    soft = ('high', 380), ('peak', 9000, 0.8, -6), ('highshelf', 4500, 0.7, -7), ('low', 8000, 0.7)
    out = np.zeros(count(0.62))
    # single quarters, each with its own two or three bounces
    falls = ((0.0, 0.088, 0.150, 0.262), (0.0, 0.060, 0.170, 0.235), (0.0, 0.105, 0.165, 0.310))[k]
    for j, at in enumerate(falls):
        number = (400112, 400113, 400115, 400116)[(j + k) % 4]
        x = s.read(f'fsd/{number}.wav', 1)
        blow = np.argmax(np.abs(x)) / SR
        y = h.cut(number, blow, 0.26, rng.uniform(0.70, 0.86), *soft, dies=0.30)
        gain = db(-1.5 * j + rng.uniform(-1.5, 1))
        s.lay(out, y, count(at), gain)
        # the tray itself: thin, and damped by its felt
        s.lay(out, h.body(0.12, rng.uniform(560, 640), ((1, 0, 0.09), (1.62, -3, 0.07), (2.31, -6, 0.05)), 0.0006), count(at), 0.17 * gain)
    return out


# ---- motors

def motor():
    """The carriage: a small motor behind a gear of nylon and four felt wheels on their rails. Three seconds that come round: every
    turn in it fits a whole number of times."""
    n = 3 * SR
    t = np.arange(n) / SR
    rng = _rng('motor')
    turns = 27  # of the gear, in the loop: nine a second
    # it is never quite even: slow waves that fit the loop
    slow = 0.55 * np.sin(TAU * 2 * t / 3 + 1) + 0.35 * np.sin(TAU * 5 * t / 3 + 2) + 0.25 * np.sin(TAU * 11 * t / 3)
    gear = TAU * turns * t / 3
    lag = 0.10 * slow + 0.05 * np.sin(gear) + 0.03 * np.sin(2 * gear + 1)
    out = np.zeros(n)
    # the whine: 34 teeth to a turn make 306 Hz
    for ratio, gain, wave in ((1, 0, 0.0), (2, -5, 1.1), (3, -9, 2.0), (4, -13, 0.4), (5, -17, 2.9), (6, -20, 1.9), (8, -25, 0.8)):
        turn = 34 * ratio * (gear + lag * 0.35 / 3)
        out += db(gain) * np.sin(turn + wave) * (0.82 + 0.13 * np.sin(gear + ratio) + 0.05 * np.sin(3 * gear))
    # the armature behind it hums, two brushes a turn
    out += 0.50 * np.sin(TAU * 459 / 3 * t + 0.2 * slow) + 0.16 * np.sin(TAU * 918 / 3 * t + 1 + 0.3 * slow)
    # the tooth that is worn, once a turn: a soft tick
    ticks = np.zeros(n)
    tick = h.level_noise(count(0.012), rng, 1700, 0.9)
    for j in range(turns):
        s.ring_lay(ticks, tick, (j + 0.02 * rng.normal()) * n / turns, rng.uniform(0.6, 1.0))
    # felt on the rail, breathing with the wheels
    roll = s.ring_eq(s.ring_noise(n, {60: -30, 200: -6, 500: 0, 1200: -5, 3000: -16, 8000: -40}, rng), ('high', 160))
    roll *= 0.75 + 0.25 * np.sin(gear / 3 + 1)
    # a real motor under it, for its grain
    grain = s.read('fsd/59328.wav', 1)[count(2.0):]
    grain = s.looped(s.respeed(grain, 0.5, n + count(0.4)), n, count(0.35))
    grain = s.ring_eq(grain, ('high', 700), ('high', 700), ('low', 4200))
    out = out / np.std(out) + 0.42 * roll / np.std(roll) + 0.20 * grain / np.std(grain) + 1.1 * ticks
    # all of it in the plastic of its housing
    return s.level(s.ring_eq(out, ('high', 130), ('peak', 620, 0.8, 3), ('peak', 1500, 1.4, 2), ('highshelf', 3000, 0.7, -5), ('low', 5500)))


def drop(k):
    """The brake lets go, the winch pays out ever faster and takes hold again; and with it a small, brave hup."""
    rng = _rng('drop', k)
    n = count(0.90)
    clack = h.cut(249931, 1.07, 0.09, 0.62, ('high', 180), ('low', 3800), dies=0.09)
    whirr = h.servo(0.80, ((0, 300), (0.35, 520), (0.8, 560), (1, 420)) if k == 0 else ((0, 330), (0.3, 560), (0.75, 500), (1, 380)), rng, 4.0, 0.45,
                    ((0, 0), (0.05, 1), (0.55, 0.75), (0.85, 0.45), (1, 0)))
    # the pawl runs over its wheel, quick at first
    ticks = np.zeros(n)
    at, gap = 0.02, 0.026
    j = 0
    while at < 0.80:
        x = h.cut(104816, (0.35, 0.42, 0.48, 0.55, 0.62, 0.68)[j % 6], 0.03, 0.85 * rng.uniform(0.95, 1.05), ('high', 500), ('low', 5200), dies=0.04)
        s.lay(ticks, x, count(at), rng.uniform(0.5, 0.9) * (1 - 0.5 * at))
        gap = 0.030 + 0.020 * (at / 0.8) + rng.uniform(-0.002, 0.002)
        at += gap
        j += 1
    stop = h.cut(392782, 0.65, 0.10, 1.25, ('high', 120), ('low', 1500), dies=0.10)
    return h.mixed(0.90, (clack, 0, -4), (whirr, 0.012, -5.5), (ticks, 0, -6), (stop, 0.79, -14), (clutch.hup(k), 0.055, 0))


def close(k):
    """Three fingers close: a soft servo, and felt on felt with the joints of brass behind it."""
    rng = _rng('close', k)
    long = (0.225, 0.205, 0.240)[k]
    whirr = h.servo(long, ((0, 420), (0.6, 640), (1, 700)) if k != 1 else ((0, 460), (0.5, 610), (1, 760)), rng, 5.0, 0.32, ((0, 0), (0.10, 0.8), (0.8, 1), (1, 0)))
    begin = h.cut(362818, (0.32, 1.39, 2.29)[k], 0.03, 0.6, ('high', 300), ('low', 3000), dies=0.03)
    felt = h.flop((1, 3, 0)[k], 0.09, 1.7, 0.08, 1700)
    joint = h.cut(249931, (0.71, 1.07, 0.71)[k], 0.05, (0.62, 0.55, 0.70)[k], ('high', 300), ('low', 3600), dies=0.05)
    out = h.mixed(0.35, (begin, 0, -12), (whirr, 0, -6), (felt, long, 0), (joint, long + 0.004, -4), (joint, long + 0.020, -9), (joint, long + 0.037, -13))
    return out


def release(k):
    """The fingers open: the servo the other way round, and a small click as they stand."""
    rng = _rng('release', k)
    whirr = h.servo(0.20 + 0.02 * k, ((0, 720 - 40 * k), (0.5, 600), (1, 430)), rng, 5.0, 0.32, ((0, 0.3), (0.06, 1), (0.7, 0.7), (1, 0)))
    joint = h.cut(249931, (1.07, 0.71)[k], 0.05, 0.75, ('high', 300), ('low', 4200), dies=0.05)
    stand = h.cut(209683, 0.31, 0.06, 0.6 + 0.08 * k, ('high', 250), ('low', 3500), dies=0.06)
    return h.mixed(0.30, (joint, 0, -3), (whirr, 0.004, -6), (stand, 0.205 + 0.02 * k, -7))


# ---- the cabinet

def nudge(k):
    """A hip against the cabinet: wood and a pane that answers, and what lies in it stirs."""
    blow = h.cut(382665, (0.14, 1.22, 2.56)[k], 0.24, (0.86, 0.80, 0.90)[k], ('high', 60), ('low', 2400), dies=0.22)
    hip = h.flop(k, 0.16, 1.2, 0.14, 900)
    pane = h.cut(392782, 0.65, 0.32, (1.0, 1.08, 0.94)[k], ('high', 90), ('low', 3200), dies=0.35)
    wood = h.body(0.12, (236, 221, 248)[k], ((1, 0, 0.09), (1.58, -2, 0.07), (2.44, -4, 0.06), (3.61, -8, 0.04)), 0.0008)
    ring = h.body(0.30, (892, 931, 866)[k], ((1, 0, 0.22), (1.41, -3, 0.18), (2.13, -6, 0.13), (3.02, -11, 0.08)), 0.0012)
    rattle = h.cut(222763, (0.60, 0.75, 0.81)[k], 0.20, (1.0, 0.92, 1.08)[k], ('high', 1100), ('high', 1100), ('low', 7000), dies=0.20)
    return h.mixed(0.35, (hip, 0, -5), (blow, 0, 0), (s.level(wood), 0.0005, -5), (pane, 0.002, -4), (s.level(ring), 0.003, -17), (rattle, 0.024, -15))


def tilt():
    """The alarm has been bumped awake: a buzzer with a cloth over it, twice, and Clutch who has never been treated like that."""
    n = count(1.2)
    t = np.arange(n) / SR
    hz = 311.13
    tone = sum(db(-4.5 * (j - 1)) * np.sin(TAU * hz / 2 * j * t + 0.5 * j * j) for j in range(1, 16))
    tone += 0.6 * sum(db(-5 * (j - 1)) * np.sin(TAU * 220 * j * t + 0.7 * j) for j in range(1, 10))
    # its hammer: 27 blows a second
    tone *= 0.55 + 0.45 * np.cos(TAU * 27 * t) ** 3
    gate = np.zeros(n)
    for a, b, much in ((0.0, 0.17, 1.0), (0.235, 0.46, 0.85)):
        gate = np.maximum(gate, much * ease((t - a) / 0.004) * ease((b - t) / 0.03) * (0.75 + 0.25 * np.exp(-(t - a) / 0.05)))
    tone = eq(s.level(tone * gate), ('high', 170), ('peak', 900, 0.8, 4), ('low', 3400, 0.7), ('low', 5000))
    knock = h.cut(382665, 0.14, 0.15, 1.0, ('high', 80), ('low', 1500), dies=0.12)
    return h.mixed(1.2, (s.level(tone), 0, 0.5), (knock, 0, -6), (clutch.eh(0), 0.56, 0))


BUBBLES = 0.100, 0.620, 0.340, 1.350, 0.710, 1.460, 1.250, 1.560, 1.620, 1.890, 2.020, 1.800, 2.330, 2.550


def slurp(k):
    """The chute draws it in: bubbles that follow each other ever faster and higher, and a pop of its lips."""
    rng = _rng('slurp', k)
    n = count(0.40)
    out = np.zeros(n)
    many = (9, 8)[k]
    for j in range(many):
        u = j / (many - 1)
        at = 0.30 * u ** 0.82
        bubble = h.cut(167454, BUBBLES[(j + 6 * k) % len(BUBBLES)], 0.075 - 0.025 * u, (0.72, 0.66)[k] * 2 ** (1.15 * u), ('high', 200), ('low', 6500), still=True, dies=0.11)
        s.lay(out, bubble, count(at), db(-6 + 6 * np.sin(np.pi * min(1, 0.25 + 0.75 * u)) + rng.uniform(-1, 1)))
    t = np.arange(count(0.34)) / SR
    # the air it draws with them, through lips that close
    hz = (420 if k == 0 else 370) * 2 ** (1.8 * (t / 0.34) ** 1.5)
    suck = s.sweep(rng.normal(size=len(t)), 1.6 * hz, 3.0) * ease(t / 0.10) * ease((0.34 - t) / 0.02) * (0.7 + 0.3 * np.sin(TAU * 27 * t))
    t = np.arange(count(0.05)) / SR
    pop = np.sin(TAU * np.cumsum(700 + 1000 * np.exp(-t / 0.007)) / SR) * fall(t, 0.035) * ease(t / 0.001)
    return h.mixed(0.40, (out, 0, 0), (s.level(suck), 0.0, -14), (s.level(pop), 0.335, -2))


# ---- the change machine

def sold(k):
    """The change machine swallows a double, thinks of it, and its till rings."""
    gulp = h.cut(418853, (0.12, 4.80)[k], 0.30, (0.78, 0.72)[k], ('high', 110), ('peak', 420, 0.8, 4), ('low', 5500), still=True, seek=0.02)
    rng = _rng('sold', k)
    n = count(0.2)
    t = np.arange(n) / SR
    # the bump that goes down its throat
    down = np.sin(TAU * np.cumsum(330 * 2 ** (-1.5 * t / 0.16)) / SR + 0.3) * ease(t / 0.004) * ease((0.17 - t) / 0.06)
    drawer = h.cut(382665, (1.22, 2.56)[k], 0.12, 1.3, ('high', 140), ('low', 2600), dies=0.12)
    ring = h.mixed(0.66, (h.body(0.62, 1244.5 if k == 0 else 1244.5, ((1, 0, 0.75), (1.004, -7, 0.6), (2.02, -9, 0.4), (2.99, -13, 0.25), (4.2, -18, 0.15)), 0.0006), 0, 0),
                   (h.body(0.55, 1864.7, ((1, 0, 0.60), (1.004, -8, 0.5), (2.02, -11, 0.3), (2.99, -16, 0.2)), 0.0006), 0.070, -4))
    lever = h.cut(249931, (1.07, 0.71)[k], 0.08, 0.68, ('high', 200), ('low', 5200), dies=0.08)
    return h.mixed(0.90, (gulp, 0, 0), (s.level(down), 0, -5), (drawer, 0.285, -6), (s.level(ring), 0.30, -6), (lever, 0.292, -5))
