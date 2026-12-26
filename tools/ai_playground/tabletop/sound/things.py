"""What lies about in the nursery and makes a noise: pieces cut out of recordings, and bodies of tin, comb and wood worked out from
their tones. Everything here is mono, begins at once and is about 1 at its loudest.
"""
import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq, fall


def cut(number, at, seconds, speed=1.0, *steps, dies=None, tail=0.35, attack=0.0003):
    """A piece of a single recording from the blow at `at` (seconds) on, `seconds` long after it was played `speed` times as fast.
    `dies` damps it: the time to -60 dB. `tail` is the share of it that is faded out."""
    x = s.read(f'fsd/{number}.wav', 1)
    x = x[max(0, count(at - 0.004)):]
    x = x[s.onset(x, 0.10, 0.03):]
    y = s.respeed(x, speed, count(seconds))
    if steps:
        y = eq(y, *steps)
    if dies:
        y = y * fall(np.arange(len(y)) / SR, dies)
    return s.level(s.fade(y, attack, tail * seconds))


def mixed(seconds, *layers):
    """Sounds laid over each other: (sound, begins at, gain in dB)."""
    out = np.zeros(count(seconds))
    for x, at, gain in layers:
        s.lay(out, x, count(at), db(gain))
    return out


def body(seconds, hz, parts, attack=0.0004, phases=None):
    """A struck body: `parts` are its tones as (times hz, dB, seconds to -60 dB). Those too high to be of use are left out."""
    t = s.clock(seconds)
    out = np.zeros(len(t))
    for k, (ratio, gain, dies) in enumerate(parts):
        if hz * ratio < 15500:
            out += db(gain) * np.sin(TAU * hz * ratio * t + (phases[k] if phases is not None else 0)) * fall(t, dies)
    return out * ease(t / attack)


# ---- tin

# a small hollow figure of sheet metal: tones close together, none of them long
SHEET = ((1, 0, 0.16), (1.47, -3, 0.13), (2.09, -2, 0.11), (2.56, -5, 0.10), (3.39, -6, 0.08), (4.08, -8, 0.07), (5.32, -11, 0.05), (6.7, -15, 0.04))


def tin(seconds, hz, rng, longer=1.0, bright=0.0):
    """Tin that is struck; every blow meets other tones of it."""
    parts = [(r * rng.uniform(0.985, 1.015), g + rng.uniform(-4, 3) + bright * np.log2(r), d * longer) for r, g, d in SHEET]
    return s.level(body(seconds, hz, parts, 0.0005, rng.uniform(-0.6, 0.6, len(parts))))


def puff(seconds, begin, end, rng, q=0.9, attack=0.004, dies=0.15):
    """Air: noise whose colour falls from `begin` to `end` Hz."""
    n = count(seconds)
    t = np.arange(n) / SR
    x = s.sweep(rng.normal(size=n), s.line(n, (0, begin), (seconds, end), bent=True), q)
    return s.level(s.fade(x * ease(t / attack) * fall(t, dies), 0, 0.3 * seconds))


def spring(seconds, hz, rng, wobble=0.05, rate=17.0, dies=0.5):
    """A coil spring that has been let go: a few inharmonic tones that all quiver together, more slowly as it comes to rest."""
    t = s.clock(seconds)
    quiver = wobble * np.exp(-t / (0.5 * dies)) * np.sin(TAU * np.cumsum(rate * (0.65 + 0.35 * np.exp(-t / 0.2))) / SR + 0.6)
    out = np.zeros(len(t))
    for ratio, gain, long in ((1, 0, 1), (2.32, -6, 0.75), (3.87, -11, 0.55), (5.9, -17, 0.4)):
        turn = np.cumsum(hz * ratio * rng.uniform(0.99, 1.01) * (1 + quiver * (1 + 0.2 * ratio))) / SR
        out += db(gain) * np.sin(TAU * turn) * fall(t, dies * long)
    return s.level(s.fade(out * ease(t / 0.0008), 0, 0.25 * seconds))


# ---- the comb of a music box and the plates of a celesta

def comb_tone(midi, velocity=0.7, seconds=None, dull=0.0, ring=1.0):
    """One tooth of a music box, after a recorded one (E5, 670 Hz): nearly a pure tone that takes four seconds to die, its octave and
    its twelfth 25 to 35 dB below, a high clang at 11.84 times its pitch that is gone in a moment, and the click of the pin. `ring` below 1 is a comb with
    more damping."""
    hz = float(s.midi_hz(midi))
    long = 4.1 * (670 / hz) ** 0.75 * ring
    seconds = seconds or min(1.15 * long, 5.0)
    hard = 7 * (velocity - 0.7)
    parts = [(1, 0, long), (1.0016, -14, long * 0.8), (2.0, -25 + hard, long * 0.8), (3.0, -29 + hard, long * 0.5), (4.0, -36 + hard, long * 0.4),
             (6.27, -19 + 2 * hard - dull, 0.30), (9.85, -24 + 2 * hard - dull, 0.10), (11.84, -15 + 2 * hard - dull, 0.34)]
    x = body(seconds, hz, parts, 0.0007)
    n = count(0.05)
    rng = np.random.default_rng(int(midi) * 7 + 1)
    pin = eq(rng.normal(size=n) * fall(np.arange(n) / SR, 0.018), ('band', 3600, 0.6), ('low', 7500)) * 0.10
    # the little wooden case speaks with it
    case = body(0.12, 1.0, ((214, 0, 0.07), (447, -3, 0.055), (803, -8, 0.04)), 0.0012)
    s.lay(x, pin, 0, db(hard - dull))
    s.lay(x, case, 0, 0.07)
    return s.fade(x, 0, 0.3 * seconds) * velocity ** 1.3


def celesta_tone(midi, velocity=0.7, seconds=None, ring=1.0):
    """A steel plate over its box, struck with felt, after a recorded one (C#4, 277 Hz)."""
    hz = float(s.midi_hz(midi))
    long = 5.8 * (277 / hz) ** 0.8 * ring
    seconds = seconds or min(1.1 * long, 4.5)
    hard = 9 * (velocity - 0.7)
    x = body(seconds, hz, ((1, 0, long), (1.0011, -16, long * 0.7), (2.0, -30, long * 0.4), (3.0, -20 + hard, 0.12), (4.6, -20 + hard, 0.07),
                           (6.64, -24 + hard, 0.05), (8.4, -30 + hard, 0.04)), 0.0016)
    n = count(0.06)
    rng = np.random.default_rng(int(midi) * 11 + 3)
    felt = eq(rng.normal(size=n) * fall(np.arange(n) / SR, 0.03), ('band', 900, 0.6), ('low', 2600)) * 0.10
    s.lay(x, felt, 0)
    return s.fade(x, 0, 0.3 * seconds) * velocity ** 1.3


def small_bell(seconds, hz, dies=0.6):
    """A small round bell, as on a clockwork toy."""
    return s.level(body(seconds, hz, ((1, 0, dies), (1.0035, -8, dies * 0.9), (2.0, -16, dies * 0.7), (2.76, -9, dies * 0.45), (5.40, -16, dies * 0.2),
                                      (8.9, -24, dies * 0.1)), 0.0006))


# ---- wood, clicks of clockwork

WOOD = (406270, 406271, 406272, 406273, 406274, 406275, 406276, 406277, 406278)
KNOCKS = ((103999, 0.025), (103999, 0.259), (103999, 0.473), (103999, 0.703), (104000, 0.125), (104000, 0.299), (104000, 0.480), (104000, 0.666))
PAWLS = ((336606, 0.0), (336606, 0.276), (336606, 0.505), (336606, 0.748), (336606, 1.037), (336606, 1.403), (336607, 0.330), (336607, 0.655),
         (336607, 0.986), (336607, 1.435))


def block(k, seconds=0.2, speed=1.0, *steps, dies=None):
    """A block of wood struck, one of nine recordings."""
    return cut(WOOD[k % len(WOOD)], 0.0, seconds, speed, *steps, dies=dies)


def pawl(k, seconds=0.06, speed=0.55, *steps):
    """One click of a small ratchet: the winding of a music box, played slower so that it is rounder."""
    number, at = PAWLS[k % len(PAWLS)]
    return cut(number, at, seconds, speed, ('low', 5200), *steps)


# ---- drums of tin and skin

SNARE = 'vsco/VSCO 1 Percussion/drums/snare/drum3_marching/snare3_'
SNARES = ((0.35, ('p_1', 'p_2', 'p_3', 'p_4')), (0.65, ('mp_1', 'click_1', 'mp_1', 'click_2')), (1.0, ('f_1', 'f_2')))


def toy_snare(velocity, seconds=0.16, speed=1.3, k=0):
    """A stroke on a toy drum: a marching drum made small by playing it faster, with its skin damped and its wires kept soft."""
    names = next(names for top, names in SNARES if velocity <= top)
    x = s.read(f'{SNARE}{names[k % len(names)]}.wav', 1)
    x = x[s.onset(x, 0.10):]
    y = s.respeed(x, speed, count(seconds))
    y = eq(y, ('high', 170), ('peak', 420 * speed, 0.9, 3), ('highshelf', 5200, 0.7, -5), ('low', 9500))
    y = y * fall(np.arange(len(y)) / SR, 2.2 * seconds)
    return s.level(s.fade(y, 0.0003, 0.35 * seconds)) * (0.25 + 0.75 * velocity)
