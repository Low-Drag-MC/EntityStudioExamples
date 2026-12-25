"""The Old One, and the storm it comes with. All its events speak through one throat: `voice`. The rest is water, planks and glass."""
import functools

import numpy as np

import sound as s
from players import longer
from sound import SR, TAU, count, db, ease, eq, fall
from things import air, bell, body, bottle, bubbles, cut, drop, drowned, grain, knock, mixed, quiet, shaped, spaced, whole

NPS = 'nps/'
MOO, SEAL, NET = NPS + 'Humpback_whale_moo_etc_25Sep01-0840.mp3', NPS + 'HASE_in_quiet_2020Aug07_1631-2.mp3', NPS + 'f7af47fb-4601-4fa3-9274-41be41b93276.mp3'


@functools.lru_cache(None)
def deep(side=0, t60=2.4):
    """The room the sea is, from under water: long, dark, without walls near by."""
    return s.room(992, t60, 2.2, 900, 0.25, 0.030)[:, side]


@functools.lru_cache(None)
def _held(source, first, last, clean):
    """A steady piece of a recording, long enough for everything."""
    x = whole(source)
    x = quiet(x, clean)[count(first):count(last)] if clean else x[count(first):count(last)]
    x = x / (np.sqrt(np.mean(x ** 2)) + 1e-9)
    # as even as a voice that doesn't breathe
    x = x / np.maximum(s.follow(x, 0.10, 0.20), 0.3)
    return longer(np.stack([x, x], 1), count(16))[:, 0]


def wander(n, rng, hz):
    """A slow random curve about 1 high."""
    k = max(4, int(n / SR * hz) + 4)
    return np.interp(np.arange(n), np.linspace(0, n, k), rng.normal(size=k))


def voice(seconds, notes, force, rng, mouth=None, under=1800, wet=-13, trill=None):
    """The one throat of the Old One: half whale, half foghorn.

    `notes` are (second, midi) points its pitch glides through, `force` (second, 0 to 1), `mouth` (second, 0 shut to 1 open; follows the force
    if left out), `under` how far up it is heard through the water in Hz, `wet` how much of the deep is around it in dB, `trill` a curve that
    multiplies the force, for the pulse before a thrust. The body of it is the horn of a lighthouse and a humpback whale, both bent to the same
    line, and folds of its own that tie them; a seal growls in it when it is angry."""
    n = count(seconds)
    t = np.arange(n) / SR
    at, midi = np.array(notes, float).T
    pitch_ = shaped_at(t, at, midi)
    push = shaped_at(t, *np.array(force, float).T)
    if trill is not None:
        push = push * trill
    wide = np.clip(push, 0, 1) if mouth is None else shaped_at(t, *np.array(mouth, float).T)
    # it is old: the pitch is never quite steady, and it shakes a little where it is held
    age = np.interp(t, (0, 0.5, 1.4), (0, 0.4, 1))
    pitch_ = pitch_ + 0.16 * wander(n, rng, 3.0) + 0.20 * age * np.sin(TAU * 4.3 * t + 1)
    hz = s.midi_hz(pitch_)
    turn = np.cumsum(hz) / SR
    # the folds: the harder it pushes, the more overtones; and every second beat a bit weaker, as in all large animals
    folds = np.zeros(n)
    tilt = 2.1 - 1.0 * push
    for k in range(1, 27):
        folds += k ** -tilt * np.sin(TAU * k * turn + 0.7 * k * k % 6.28) * np.interp(k * hz, (0, 3000, 4000), (1, 1, 0))
    folds *= 1 - 0.30 * push * (0.5 + 0.5 * np.sin(np.pi * turn * 1.0))
    horn = s.respeed(_held(371290, 0.55, 3.25, 0), hz / 105.8, n)
    second = s.respeed(_held(99630, 0.60, 5.8, 0), 2 * hz / 139.0 * 2 ** (0.10 / 12), n)
    whale = eq(s.respeed(_held(MOO, 25.55, 27.15, 1.5), hz / 100.5, n), ('low', 1600))
    seal = eq(s.respeed(_held(SEAL, 10.4, 15.2, 1.2), 0.55 * (hz / 73.4) ** 0.5, n), ('high', 90), ('low', 2600))
    beat = 0.35 + 0.65 * (0.5 + 0.5 * np.sin(TAU * turn)) ** 2
    even = lambda x: x / (np.sqrt(np.mean(x ** 2)) + 1e-9)
    x = 1.05 * even(folds) + 0.95 * even(horn) + 0.30 * even(second) * (0.3 + 0.7 * push) + 0.38 * even(whale) + 0.50 * push ** 2 * even(seal) * beat
    # the throat: three hollows that open with the mouth
    x = 0.50 * x + 0.9 * s.sweep(x, 170 + 120 * wide, 1.6) + 0.8 * s.sweep(x, 420 + 380 * wide, 2.0) + 0.55 * s.sweep(x, 950 + 750 * wide, 2.2)
    # pressed until it is about to break
    x = np.tanh(x * (0.25 + 0.75 * push) * 0.5) / 0.5
    x = x * push ** 1.25
    # air that comes with it
    foam = even(eq(_held(NET, 52.0, 63.0, 0)[:n], ('high', 60))) * push ** 1.6
    x = x + 0.10 * eq(foam, ('low', 1500))
    x = eq(x, ('high', 34), ('low', under, 0.6), ('low', 2.2 * under, 0.7))
    far = s.convolve(x, deep())
    return s.level(x + db(wet) * far)


def shaped_at(t, at, value):
    """A smooth curve through points in time."""
    k = np.clip(np.searchsorted(at, t, 'right') - 1, 0, len(at) - 2)
    return value[k] + (value[k + 1] - value[k]) * ease((t - at[k]) / (at[k + 1] - at[k]))


def rush(seconds, first, shape, low=60, high=1600):
    """Masses of water with air in them, heard from inside: a net of bubbles that whales blow."""
    n = count(seconds)
    x = whole(NET)[count(first):count(first) + n]
    return s.level(eq(x, ('high', low), ('low', high, 0.6)) * shaped(n, shape))


# ---- what it does

def roars(v):
    """Under water, one line of its song: it calls, it asks, it is angry."""
    rng = np.random.default_rng(500 + v)
    long = 3.2
    notes, force = (
        (((0, 40), (0.35, 45), (1.1, 45.3), (1.9, 43), (3.0, 37.5), (3.2, 37)), ((0, 0.25), (0.10, 0.6), (0.6, 1.0), (1.4, 0.75), (2.4, 0.25), (3.0, 0), (3.2, 0))),
        (((0, 44), (0.25, 42), (0.8, 50), (1.4, 49.5), (2.2, 45), (3.2, 39)), ((0, 0.3), (0.10, 0.55), (0.8, 0.95), (1.4, 1.0), (2.2, 0.45), (3.0, 0), (3.2, 0))),
        (((0, 38), (0.5, 38), (0.75, 45), (0.95, 45), (1.3, 40), (1.9, 43), (3.2, 36)), ((0, 0.3), (0.10, 0.8), (0.42, 0.7), (0.60, 0.35), (0.95, 1.0), (1.8, 0.8), (2.6, 0.3), (3.1, 0), (3.2, 0))))[v]
    x = voice(long, notes, force, rng, under=2600)
    foam = rush(2.6, 30 + 6 * v, ((0, 0.3), (0.2, 1), (1, 0)), 70, 1300)
    rise = bubbles(2.6, rng, 40, 120, 700, ((0, 0.4), (0.4, 1), (1, 0.2)))
    return s.fade(bottle(mixed(long, (x, 0, 0), (foam, 0, -16), (rise, 0.2, -20)), -15), 0.004, 0.25)


THRUST = 1.7


def aims(v):
    """It turns towards the boat: a groan that climbs, with a pulse in it that comes quicker and quicker. It is 1.7 s to the thrust, and it is
    loudest there; what comes after is only the wake."""
    rng = np.random.default_rng(510 + v)
    long = 2.05
    t = s.clock(long)
    # the pulse: from two a second to nine
    turn = np.cumsum(np.interp(t, (0, THRUST), (2.2, 9.5))) / SR
    pulse = 0.62 + 0.38 * np.cos(TAU * (turn - turn[count(THRUST) - 1]))
    pulse = np.where(t > THRUST, 1.0, pulse)
    notes = ((0, 38), (0.5, (39, 38)[v]), (THRUST, (50, 48.5)[v]), (THRUST + 0.12, (51, 50)[v]), (long, 43))
    x = voice(long, notes, ((0, 0.30), (0.06, 0.42), (0.8, 0.50), (THRUST - 0.22, 0.68), (THRUST - 0.02, 1.0), (THRUST + 0.06, 0.8), (THRUST + 0.26, 0), (long, 0)), rng, under=2200, trill=pulse)
    foam = rush(long, 36 + 7 * v, ((0, 0.15), (0.45, 0.3), (THRUST / long, 1), (1, 0)), 60, 1500)
    drum = sum(s.lay(np.zeros(len(t)), body(0.22, 52, ((1, 0, 0.20), (1.7, -7, 0.12))), k, db(-10 + 9 * k / count(THRUST))) for k in np.flatnonzero(np.diff(np.floor(turn - turn[count(THRUST) - 1] + 1e-6)) > 0))
    return s.fade(bottle(mixed(long, (x, 0, 0), (foam, 0, -13), (drum, 0, -9)), -16), 0.006, 0.12)


def planks(rng, v):
    """Planks that break: three cracks of a real one, splinters, and nails that let go."""
    a = cut(349267, (0.480, 0.920)[v], 0.55, 0.78, ('high', 60), dies=0.8)
    b = cut(183453, (1.000, 0.060)[v], 0.45, 0.72, ('high', 80), ('low', 6500), dies=0.7)
    c = cut(349268, (0.560, 0.300)[v], 0.45, 0.85, ('high', 120), dies=0.6)
    chips = np.zeros(count(0.9))
    for k in range(16):
        s.lay(chips, knock(0.06, rng.uniform(420, 1500), rng, rng.uniform(0.02, 0.05)), count(0.10 + 0.7 * rng.beta(1.2, 2.6)), rng.uniform(0.2, 1) ** 1.5)
    return s.level(mixed(1.0, (a, 0, 0), (b, 0.012, -3), (c, 0.085, -5), (chips, 0, -13)))


def rams(v):
    """It hits the boat: the blow, planks, water, and its own grunt."""
    rng = np.random.default_rng(520 + v)
    blow = mixed(0.9, (cut(336487, 0.030, 0.85, 0.62, ('high', 30), ('low', 900), dies=0.9), 0, 0), (body(0.6, (58, 54)[v], ((1, 0, 0.45), (1.62, -6, 0.25), (2.4, -10, 0.16))), 0, 0),
                 (cut(361030, 0.004, 0.40, 0.60, ('low', 2500), dies=0.5), 0, -3), (cut(389665, 0.475, 0.6, 0.8, ('high', 35), dies=0.6), 0, -2))
    wood = planks(rng, v)
    water = cut(*((212143, 0.004) if v == 0 else (9508, 0.180)), 1.3, 0.72, ('high', 90), ('highshelf', 5000, 0.7, -4), dies=2.0, tail=0.5, seek=0.02)
    grunt = voice(1.4, ((0, (45, 47)[v]), (0.10, (46, 48)[v]), (0.55, 38), (1.4, 33)), ((0, 0.6), (0.06, 1.0), (0.35, 0.7), (0.9, 0.12), (1.2, 0), (1.4, 0)), rng, under=2200)
    drips = bubbles(0.9, rng, 22, 500, 2600, ((0, 0), (0.4, 1), (1, 0.4)))
    return s.fade(bottle(spaced(mixed(1.5, (blow, 0, -3), (wood, 0.004, 2), (water, 0.03, -3), (grunt, 0.02, -5), (drips, 0.55, -20)), 1.9), -13), 0, 0.3)


def misses(v):
    """It goes past: the water is pushed ahead of it, and closes behind it."""
    rng = np.random.default_rng(530 + v)
    long = 1.45
    swell = rush(1.4, 41 + 9 * v, ((0, 0.25), (0.28, 1), (0.5, 0.45), (1, 0)), 70, 2600)
    past = air(1.2, ((0, 260), (0.30, 1100), (0.45, 520), (1, 170)), rng, 1.0, ((0, 0.15), (0.32, 1), (0.55, 0.4), (1, 0)))
    x = voice(long, ((0, 46), (0.32, 47), (0.62, 41), (long, 37)), ((0, 0.35), (0.30, 0.95), (0.62, 0.5), (1.2, 0), (long, 0)), rng, under=2000)
    wash = cut(389621, 0.60, 1.0, 0.8, ('high', 150), ('low', 5000), seek=0, attack=0.10, tail=0.6)
    return s.fade(bottle(mixed(long, (x, 0, -3), (swell, 0, 0), (past, 0, -4), (wash, 0.32, -7)), -13), 0.004, 0.25)


def dives(v):
    """It goes down and pulls everything with it: a slap of the tail, a throat of water, its call that sinks."""
    rng = np.random.default_rng(540 + v)
    long = 2.0
    slap = mixed(0.7, (cut(361030, 0.004, 0.5, (0.55, 0.62)[v], ('high', 40), ('low', 3500), dies=0.7), 0, 0), (cut(212143, 0.004, 0.68, 0.8, ('high', 120), dies=1.2), 0, -3))
    n = count(1.7)
    u = np.linspace(0, 1, n)
    # the hole it leaves drinks: a gurgle whose bubbles grow as they are pulled down
    pull = np.zeros(n)
    for k in range(46):
        w = rng.uniform(0, 1) ** 0.8
        hz = 620 * (1 - 0.78 * w) * rng.uniform(0.7, 1.4)
        s.lay(pull, drop(0.20, hz, 0.05 + 12 / hz, -0.02), count(0.05 + 1.35 * w), rng.uniform(0.3, 1))
    suck = s.sweep(whole(NET)[count(44 + 8 * v):][:n], 900 * (1 - 0.82 * u), 1.1) * shaped(n, ((0, 0.2), (0.25, 1), (0.6, 0.6), (1, 0)))
    x = voice(long, ((0, (45, 47)[v]), (0.3, (45, 46)[v]), (1.3, 34), (long, 31)), ((0, 0.5), (0.15, 0.9), (0.8, 0.6), (1.5, 0.1), (1.8, 0), (long, 0)), rng, under=1500)
    return s.fade(bottle(mixed(long, (slap, 0, -1), (s.level(suck), 0.02, -3), (s.level(pull), 0.04, -8), (x, 0.03, -4)), -13), 0, 0.35)


# ---- its light

def hum(n, seconds, ring=True):
    """The light on its back as it turns, for `n` samples: D and its fifth, two strings of each that drift apart and together. With `ring`
    everything goes round in `seconds`."""
    t = np.arange(n) / SR
    near = lambda hz: round(hz * seconds) / seconds if ring else hz
    x = np.zeros(n)
    for hz, apart, gain in ((73.42, 1 / 3, 0), (146.83, 1 / 3, -3), (220.0, 1 / 6, -8), (293.66, 1 / 2, -11), (440.0, 1 / 3, -19), (587.33, 1 / 2, -23)):
        x += db(gain) * (np.sin(TAU * near(hz) * t + hz) + 0.85 * np.sin(TAU * (near(hz) + apart) * t + 2 * hz))
    return x / 3


def light_loop():
    """Six seconds: one turn of the light. As its beam comes by, the glass answers high up."""
    seconds = 6.0
    n = count(seconds)
    t = np.arange(n) / SR
    beam = np.exp(-((t - 3.0) / 0.75) ** 2)
    glass = sum(db(gain) * np.sin(TAU * round(hz * seconds) / seconds * t + hz) for hz, gain in ((880, 0), (881, -3), (1174.7, -5), (1760, -12))) * beam
    rng = np.random.default_rng(550)
    wheels = np.zeros(n)
    # the works that turn it: a soft tick, a second of two
    for k in range(12):
        s.ring_lay(wheels, knock(0.08, 310 if k % 2 else 262, rng, 0.05), k * n / 12, 1.0 if k % 2 else 0.8)
    x = hum(n, seconds) * (0.80 + 0.20 * np.cos(TAU * (t - 3.0) / seconds)) + 0.030 * glass + 0.022 * eq(wheels, ('low', 1500))
    return s.ring_eq(x, ('high', 45))


# ---- at the ear, both sides

def both(x, rng, wide=0.6, turn=0.011):
    """A mono sound made broad: each side hears it through its own, very short, scattering of the water."""
    n = count(turn)
    out = []
    for _ in range(2):
        h = rng.normal(size=n) * np.exp(-np.arange(n) / (0.35 * n))
        h = wide * h / np.sqrt(np.sum(h ** 2))
        h[0] += 1
        out.append(s.convolve(x, h / np.sqrt(np.sum(h ** 2))))
    return np.stack(out, 1)


def beside(a, b):
    n = min(len(a), len(b))
    return np.stack([a[:n], b[:n]], 1)


def stereo(seconds, *layers):
    """As `mixed`, for both sides: mono layers are put in the middle, or where a fourth number says."""
    out = np.zeros((count(seconds), 2))
    for x, at, gain, *where in layers:
        s.lay(out, s.pan(x, where[0] if where else 0) / np.sqrt(2) if x.ndim == 1 else x, count(at), db(gain))
    return out


def breach():
    """It leaps over the boat. In the clip it is out of the water at 0.4 s, highest at 1.35 and back in at 2.3: the sea opens, then there is
    nothing but dripping and the hum of its light overhead, and then it comes down. `crash` begins where this ends."""
    rng = np.random.default_rng(560)
    long = 2.32
    n = count(long)
    # what stands in the sea is torn up with it
    opens = stereo(1.15, (cut(212143, 0.004, 1.1, 0.55, ('high', 45), tail=0.7, seek=0.02), 0, -2, -0.4), (cut(195877, 12.135, 1.1, 0.60, ('high', 45), tail=0.7, seek=0.02), 0.03, -2, 0.4),
                   (cut(391969, 5.690, 1.0, 0.62, ('high', 150), tail=0.7, seek=0.02), 0.10, -9, -0.6), (cut(391969, 3.480, 1.0, 0.58, ('high', 150), tail=0.7, seek=0.02), 0.16, -9, 0.6),
                   (cut(361030, 0.004, 0.5, 0.45, ('low', 900), dies=0.7), 0, -2), (body(0.7, 46, ((1, 0, 0.6), (1.5, -6, 0.3))), 0, -4))
    opens = opens * shaped(len(opens), ((0, 1), (0.42, 1), (0.85, 0.10), (1, 0)))[:, None]
    call = voice(1.15, ((0, 41), (0.35, 50), (0.62, 50.4), (1.15, 43)), ((0, 0.5), (0.08, 0.95), (0.45, 1.0), (0.75, 0.5), (1.0, 0), (1.15, 0)), rng, under=5200, wet=-13)
    # overhead: drops from its belly, near, far, left, right
    drips = np.zeros((n, 2))
    for t in np.sort(0.80 + 1.30 * rng.beta(1.3, 1.5, 34)):
        hz = np.exp(rng.uniform(np.log(620), np.log(2900)))
        s.lay(drips, s.pan(drop(0.16, hz, 0.03 + 16 / hz, rng.uniform(0.02, 0.12)), rng.uniform(-0.9, 0.9)), count(t), rng.uniform(0.15, 1.0) ** 1.4)
    for t, number, at, where in ((0.98, 386440, 3.24, -0.5), (1.32, 386440, 5.57, 0.45), (1.63, 386440, 3.24, 0.1)):
        s.lay(drips, s.pan(cut(number, at, 0.30, 0.9, ('high', 300), dies=0.4, still=True, seek=0.02), where), count(t), 0.8)
    light = hum(n, 0, False) * shaped(n, ((0, 0), (0.36, 0), (0.46, 0.9), (0.58, 1), (0.74, 0.8), (0.90, 0.2), (1, 0)))
    light = both(eq(light, ('high', 60), ('lowshelf', 130, 0.7, -7)), rng, 0.5)
    # and down it comes, and brings its wind
    wind = beside(air(0.75, ((0, 180), (1, 900)), rng, 0.8, ((0, 0), (0.93, 1), (1, 0.7))), air(0.75, ((0, 190), (1, 950)), rng, 0.8, ((0, 0), (0.93, 1), (1, 0.7))))
    x = stereo(long, (opens, 0, 0), (both(call, rng, 0.5), 0.02, -5), (drips / np.max(np.abs(drips)), 0, -17), (light / np.max(np.abs(light)), 0, -22), (wind, long - 0.75, -8))
    return s.fade(bottle(x, -14), 0.0003, 0.02)


def crash():
    """It falls back in."""
    rng = np.random.default_rng(570)
    long = 3.4
    hit = stereo(3.0, (cut(361030, 0.004, 0.6, 0.42, ('high', 28), ('low', 2200), dies=0.9), 0, 0), (cut(336487, 0.030, 1.2, 0.50, ('high', 26), ('low', 500), dies=1.2), 0, -1),
                 (body(1.0, 41, ((1, 0, 0.9), (1.55, -5, 0.5), (2.3, -9, 0.3))), 0, -2), (cut(212143, 0.004, 2.8, 0.46, ('high', 40), tail=0.6, seek=0.02), 0, 0, -0.45),
                 (cut(195877, 12.135, 2.8, 0.52, ('high', 40), tail=0.6, seek=0.02), 0.012, 0, 0.45), (cut(9508, 0.180, 2.2, 0.62, ('high', 60), tail=0.6, seek=0.02), 0.05, -5, 0.1))
    curtain = stereo(3.0, *((cut(391969, at, 1.4, speed, ('high', 180), ('highshelf', 5000, 0.7, -3), tail=0.7, seek=0.02), t, gain, where) for at, speed, t, gain, where in
                            ((5.690, 0.66, 0.35, -9, -0.7), (3.480, 0.62, 0.55, -9, 0.7), (4.655, 0.70, 0.80, -11, -0.2), (2.205, 0.64, 1.05, -13, 0.4))))
    # what was thrown up comes down again: a rain of single drops
    rain = np.zeros((count(long), 2))
    for t in 0.6 + 2.3 * rng.beta(1.6, 2.4, 90):
        hz = np.exp(rng.uniform(np.log(500), np.log(3200)))
        s.lay(rain, s.pan(drop(0.12, hz, 0.025 + 12 / hz, rng.uniform(0, 0.12)), rng.uniform(-0.95, 0.95)), count(t), rng.uniform(0.1, 1.0) ** 1.6)
    swell = both(rush(2.4, 33, ((0, 0.6), (0.15, 1), (1, 0)), 40, 900), rng, 0.7)
    call = voice(1.6, ((0, 46), (0.4, 38), (1.6, 32)), ((0, 0.7), (0.15, 0.8), (0.8, 0.25), (1.3, 0), (1.6, 0)), rng, under=1200)
    x = stereo(long, (hit / np.max(np.abs(hit)), 0, 0), (curtain, 0, -3), (rain / np.max(np.abs(rain)), 0, -20), (swell, 0.05, -9), (both(call, rng, 0.5), 0.05, -12))
    return s.fade(bottle(eq(x, ('highshelf', 1500, 0.6, 4)), -13), 0.0003, 0.6)


def sinks():
    """The boat goes down: the sea closes over one's ears, planks groan, bubbles go up past them."""
    rng = np.random.default_rng(580)
    long = 3.0
    n = count(long)
    t = np.arange(n) / SR
    over = stereo(1.2, (cut(322391, 0.300, 1.1, 0.85, ('high', 60), tail=0.6, seek=0.03), 0, 0, -0.35), (cut(212143, 0.004, 1.1, 0.8, ('high', 60), tail=0.6, seek=0.02), 0, -4, 0.35))
    over = spaced(over, long)
    # the lid comes down
    lid = np.exp(np.interp(t, (0, 0.18, 0.55, 3), np.log((9000, 4000, 480, 260))))
    over = np.stack([s.sweep(s.sweep(over[:, k], lid, 0.7, 'low'), 1.5 * lid, 0.7, 'low') for k in range(2)], 1)
    up = np.zeros((n, 2))
    for at in np.sort(0.15 + 2.3 * rng.beta(1.2, 1.9, 60)):
        hz = 110 * 6.5 ** rng.uniform(0, 1)
        s.lay(up, s.pan(drop(0.30, hz, 0.04 + 14 / hz, rng.uniform(0.02, 0.10)), rng.uniform(-0.8, 0.8)), count(at), (110 / hz) ** 0.3 * rng.uniform(0.2, 1))
    hull = stereo(long, (drowned(cut(273466, 2.90, 1.3, 0.42, ('high', 60), seek=0, attack=0.1), 700), 0.35, 0, -0.3), (drowned(cut(402465, 3.050, 0.8, 0.45), 420), 0.75, -2, 0.2),
                  (drowned(cut(264163, 0.10, 1.2, 0.36, seek=0, attack=0.15), 800), 1.0, -7, 0.4))
    dark = both(rush(2.9, 47, ((0, 0), (0.25, 1), (0.6, 0.6), (1, 0)), 35, 380), rng, 0.8)
    x = stereo(long, (over, 0, 0), (up / np.max(np.abs(up)), 0, -7), (hull, 0, -6), (dark, 0.05, -5))
    far = np.stack([s.convolve(x[:, k], deep(k)) for k in range(2)], 1)
    return s.fade(x + db(-9) * far, 0.0003, 0.7)


def plucked():
    """The message comes out of its mouth: a cork pops, paper, and it is quiet."""
    rng = np.random.default_rng(590)
    cork = mixed(0.35, (cut(434143, 0.700, 0.30, 0.95, ('high', 90), dies=0.35, seek=0.05), 0, 0), (drop(0.14, 330, 0.12, 0.05), 0, -6), (body(0.3, 392, ((1, 0, 0.28), (1.51, -9, 0.2))), 0.002, -13))
    paper = cut(112579, 5.215, 0.52, 0.86, ('high', 220), ('highshelf', 4000, 0.7, -5), seek=0, attack=0.02, tail=0.4)
    paper = s.level(s.press(paper, -24, 3, 0.001, 0.05))
    open_ = cut(112579, 7.140, 0.46, 0.82, ('high', 220), ('highshelf', 4000, 0.7, -6), seek=0, attack=0.02, tail=0.5)
    open_ = s.level(s.press(open_, -24, 3, 0.001, 0.05))
    glass = body(1.6, float(s.midi_hz(86)), ((1, 0, 1.5), (1.0016, -7, 1.4), (2.76, -18, 0.5)), 0.004)
    wet = cut(386440, 5.572, 0.5, 0.95, ('high', 300), dies=0.5, still=True, seek=0.02)
    x = stereo(2.4, (cork, 0, 0), (glass, 0.004, -22, 0.1), (paper, 0.30, -6, -0.25), (open_, 0.86, -8, 0.2), (wet, 1.52, -19, 0.35))
    return s.fade(bottle(x, -13), 0, 0.5)


def gives():
    """It goes home. One long kind note: it comes from below to the A, holds it, and lets it sink into the D."""
    rng = np.random.default_rng(600)
    long = 4.6
    x = voice(long, ((0, 40.5), (0.55, 45), (2.5, 45), (3.3, 38), (long, 38)), ((0, 0.16), (0.12, 0.26), (0.9, 0.52), (2.0, 0.50), (3.0, 0.38), (4.0, 0.08), (4.5, 0), (long, 0)), rng,
              mouth=((0, 0.1), (0.9, 0.55), (2.2, 0.75), (3.4, 0.35), (long, 0.1)), under=1900, wet=-5)
    n = count(long)
    t = np.arange(n) / SR
    # what the glass makes of it: its overtones, purely, F sharp among them
    halo = sum(db(gain) * np.sin(TAU * hz * t + 0.4 * np.sin(TAU * 0.6 * t + hz)) for hz, gain in ((440, 0), (739.99, -4), (880, -5), (1108.7, -13), (1480, -14)))
    halo *= shaped_at(t, np.array((0, 0.7, 1.7, 3.0, 4.2, long)), np.array((0, 0.2, 1, 0.8, 0.15, 0)))
    up = bubbles(3.2, rng, 18, 200, 900, ((0, 0.3), (0.5, 1), (1, 0.3)))
    return s.fade(bottle(mixed(long, (x, 0, 0), (s.level(halo), 0, -24), (up, 0.5, -27)), -13), 0.02, 0.6)


# ---- the sky

BOLTS = ((242013, 0.058, 4.8, 0.90), (394070, 1.750, 4.2, 0.85), (237519, 4.654, 4.8, 0.92), (434352, 17.192, 4.6, 0.80))


def thunder(v):
    """Behind thick glass: the glass takes its edge and hums with it."""
    number, at, long, speed = BOLTS[v]
    x = cut(number, at, long, speed, ('high', 28), ('low', 1500, 0.6), tail=0.55, attack=0.004, seek=0)
    dull = eq(x, ('low', 520, 0.6))
    # the pane: a few low tones of a great sheet of glass
    pane = np.zeros(count(0.9))
    rng = np.random.default_rng(610)
    for hz in (96, 143, 187, 251, 318, 402, 523, 689, 871):
        pane += rng.uniform(0.4, 1) * (96 / hz) ** 0.4 * np.sin(TAU * hz * s.clock(0.9) + rng.uniform(0, 6)) * fall(s.clock(0.9), rng.uniform(0.5, 0.9))
    pane = s.fade(pane, 0.002, 0.2) / np.sqrt(np.sum(pane ** 2))
    y = dull + 0.30 * x + db(-9) * s.convolve(x, pane)
    return s.fade(bottle(s.level(y), -15), 0.003, 0.35 * long)


def storm_comes():
    """The light goes, the glass groans, thunder far away, and from the deep a horn."""
    rng = np.random.default_rng(620)
    long = 7.4
    n = count(long)
    t = np.arange(n) / SR
    # the stars go out: glass tones that sag and sink
    x = np.zeros((n, 2))
    for k, (name, at, sinks_) in enumerate((('A5', 0.0, 5), ('F#5', 0.12, 6), ('D5', 0.30, 7), ('A4', 0.55, 7))):
        m = count(2.6)
        u = np.arange(m) / SR
        hz = float(s.midi_hz(s.note(name))) * 2 ** (-sinks_ * ease(u / 2.4) / 12)
        tone = np.sin(TAU * np.cumsum(hz) / SR) + 0.25 * np.sin(TAU * np.cumsum(2.76 * hz) / SR) * fall(u, 0.5)
        s.lay(x, s.pan(tone * ease(u / 0.006) * fall(u, 2.4), (-0.4, 0.4, -0.2, 0.2)[k]), count(at), db(-19 - 1.5 * k))
    # the glass groans: a pane that is bent, slipping and holding
    groan = np.zeros((n, 2))
    for at, seconds, first, last, where, loud in ((0.9, 1.9, 118, 82, -0.5, 1.0), (2.5, 1.5, 92, 131, 0.5, 0.8), (4.6, 1.3, 104, 70, -0.1, 0.6)):
        m = count(seconds)
        u = np.linspace(0, 1, m)
        rate = np.exp(np.interp(u, (0, 0.4, 1), np.log((first, 0.5 * (first + last), last)))) * (1 + 0.05 * wander(m, rng, 9))
        turn = np.cumsum(rate) / SR
        slip = 2 * (turn % 1) - 1
        slip = eq(slip, ('high', 90))
        y = s.sweep(slip, 640 + 260 * np.sin(np.pi * u), 6) + 0.7 * s.sweep(slip, 1370 - 300 * u, 9) + 0.45 * s.sweep(slip, 2350 + 200 * u, 12) + 0.5 * s.sweep(slip, 260, 3)
        y = s.level(y * np.sin(np.pi * u) ** 1.2 * (0.6 + 0.4 * np.clip(0.5 + wander(m, rng, 12), 0, 1)))
        s.lay(groan, s.pan(y, where), count(at), loud)
    bolt = cut(394071, 2.20, 4.6, 0.85, ('high', 28), ('low', 420), ('low', 900), seek=0, attack=0.45, tail=0.6)
    bolt2 = cut(414064, 1.35, 3.0, 0.90, ('high', 28), ('low', 350), seek=0, attack=0.10, tail=0.6)
    horn = voice(3.3, ((0, 36.5), (0.45, 38), (2.4, 38), (3.3, 36)), ((0, 0.10), (0.5, 0.48), (1.5, 0.62), (2.3, 0.45), (3.0, 0), (3.3, 0)), rng, under=900, wet=-2)
    wind = beside(air(5.6, ((0, 210), (0.5, 320), (1, 260)), rng, 2.2, ((0, 0), (0.6, 1), (0.85, 0.8), (1, 0))), air(5.6, ((0, 200), (0.5, 340), (1, 250)), rng, 2.2, ((0, 0), (0.6, 1), (0.85, 0.8), (1, 0))))
    neck = both(s.level(np.sin(TAU * 146.83 * s.clock(5.0) + 0.6 * np.sin(TAU * 0.7 * s.clock(5.0))) * shaped(count(5.0), ((0, 0), (0.55, 1), (0.8, 0.7), (1, 0)))), rng, 0.6)
    x = stereo(long, (x, 0, 0), (groan / np.max(np.abs(groan)), 0, -13), (both(bolt, rng, 0.8), 1.9, -3), (both(bolt2, rng, 0.8), 4.6, -8), (both(horn, rng, 0.6), 3.9, -2.5), (wind, 1.7, -19), (neck, 2.3, -22))
    x = bottle(x, -13)
    return s.fade(s.eq(x, ('high', 28)), 0.002, 0.9)
