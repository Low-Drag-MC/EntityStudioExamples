"""What the machine and the toys are made of: pieces cut out of recordings, small motors, glass and lamps worked out from their tones.
Everything here is mono, begins at once and is about 1 at its loudest.
"""
import numpy as np
from scipy.signal import istft, stft

import sound as s
from sound import SR, TAU, count, db, ease, eq, fall


def quiet(x, much=1.6, floor=0.08, size=1024):
    """Takes the steady noise of a recording away: what is there in its softest moments."""
    pad = np.concatenate([np.zeros(size), x, np.zeros(size)])
    _, _, z = stft(pad, SR, nperseg=size, noverlap=size * 3 // 4)
    m = np.abs(z)
    hum = np.percentile(m[:, 4:-4], 12, axis=1, keepdims=True)
    gain = np.clip(1 - much * hum / (m + 1e-12), floor, 1)
    gain = (gain + np.roll(gain, 1, 0) + np.roll(gain, -1, 0)) / 3
    _, y = istft(z * gain, SR, nperseg=size, noverlap=size * 3 // 4)
    return y[size:size + len(x)]


_QUIET = {}


def cut(number, at, seconds, speed=1.0, *steps, dies=None, tail=0.35, attack=0.0003, still=False, seek=0.03):
    """A piece of a single recording from the blow at `at` (seconds) on, `seconds` long after it was played `speed` times as fast.
    `dies` damps it: the time to -60 dB. `tail` is the share of it that is faded out, `still` takes the room's noise out of it, `seek`
    is how far behind `at` the blow is looked for (0: begins exactly there)."""
    if still:
        if number not in _QUIET:
            _QUIET[number] = quiet(s.read(f'fsd/{number}.wav', 1))
        x = _QUIET[number]
    else:
        x = s.read(f'fsd/{number}.wav', 1)
    x = x[max(0, count(at - 0.004 if seek else at)):]
    if seek:
        x = x[s.onset(x, 0.10, seek):]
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


def air(seconds, points, rng, q=0.9, shape=((0, 0), (0.3, 1), (1, 0))):
    """Moving air: noise whose colour goes through (share, Hz) points and whose level through (share, 0 to 1) ones."""
    n = count(seconds)
    u = np.linspace(0, 1, n)
    at, hz = np.array(points, float).T
    x = s.sweep(rng.normal(size=n), np.exp(np.interp(u, at, np.log(hz))), q)
    at, loud = np.array(shape, float).T
    k = np.clip(np.searchsorted(at, u, 'right') - 1, 0, len(at) - 2)
    x *= loud[k] + (loud[k + 1] - loud[k]) * ease((u - at[k]) / (at[k + 1] - at[k]))
    return s.level(x)


# ---- lamps and glass

def glass(seconds, midi, dies=1.2, soft=0.0):
    """A small glass touched with a fingertip: nearly a pure tone, a second one that beats with it, and a high one that is gone at once."""
    hz = float(s.midi_hz(midi))
    return s.level(body(seconds, hz, ((1, 0, dies), (1.0022, -9, dies * 0.8), (2.0, -21 - soft, dies * 0.5), (2.76, -17 - soft, dies * 0.28), (5.40, -23 - 2 * soft, dies * 0.12)),
                        0.0008 + 0.0004 * soft))


def lamp(seconds, midi, dies=0.35, glow=0.004):
    """A lamp that comes on and is heard: a soft square tone, as from the little loudspeaker of the machine."""
    hz = float(s.midi_hz(midi))
    t = s.clock(seconds)
    out = sum(db(gain) * np.sin(TAU * hz * k * t + 0.4 * k) * fall(t, dies / (1 + 0.25 * k)) for k, gain in ((1, 0), (2, -17), (3, -13), (4, -26), (5, -22), (7, -29)) if hz * k < 12000)
    return s.level(out * ease(t / glow))


# ---- small motors

def servo(seconds, points, rng, teeth=5.5, wear=0.5, loud=((0, 0), (0.08, 1), (0.85, 1), (1, 0))):
    """A little geared motor: the whine of its teeth, whose pitch goes through (share, Hz) points, uneven once a turn, and what its grease
    and its brushes add. `teeth` turns come to a whine of 100 Hz at that many a second."""
    n = count(seconds)
    t = np.arange(n) / SR
    u = np.linspace(0, 1, n)
    at, hz = np.array(points, float).T
    k = np.clip(np.searchsorted(at, u, 'right') - 1, 0, len(at) - 2)
    f = np.exp(np.log(hz[k]) + (np.log(hz[k + 1]) - np.log(hz[k])) * ease((u - at[k]) / (at[k + 1] - at[k])))
    # it takes a moment to come up to speed and to stop
    f = f * (1 - 0.35 * np.exp(-t / 0.018)) * (1 - 0.30 * np.exp(-(seconds - t) / 0.020))
    round_ = np.cumsum(f * teeth / 100) / SR * TAU
    f = f * (1 + 0.006 * np.sin(round_) + 0.004 * np.sin(2 * round_ + 1))
    turn = np.cumsum(f) / SR * TAU
    whine = np.sin(turn) + 0.42 * np.sin(2 * turn + 0.7) + 0.30 * np.sin(3 * turn + 2.0) + 0.12 * np.sin(4 * turn + 0.3) + 0.10 * np.sin(5.04 * turn)
    whine *= 0.80 + 0.14 * np.sin(round_ + 0.5) + 0.06 * np.sin(3 * round_)
    noise = rng.normal(size=n)
    grease = s.sweep(noise, 2.1 * f, 1.4) * (0.7 + 0.3 * np.sin(turn / 2))
    grease /= np.sqrt(np.mean(grease ** 2))
    out = 0.7 * whine + 0.5 * wear * grease
    at, much = np.array(loud, float).T
    k = np.clip(np.searchsorted(at, u, 'right') - 1, 0, len(at) - 2)
    out *= much[k] + (much[k + 1] - much[k]) * ease((u - at[k]) / (at[k + 1] - at[k]))
    # in a box of thin plastic
    return s.level(eq(out, ('high', 220), ('peak', 1150, 1.2, 3), ('peak', 2400, 1.6, 2), ('low', 5200, 0.7)))


# ---- cloth and stuffing

FALLS = ((346692, 0.49), (346693, 0.80), (346694, 0.48), (346695, 0.63))


def flop(k, seconds=0.3, speed=1.0, dies=None, dull=2600):
    """Something soft falls: one of four recordings of a body that lets itself fall."""
    number, at = FALLS[k % 4]
    return cut(number, at, seconds, speed, ('high', 55), ('low', dull, 0.7), dies=dies or 2.2 * seconds, seek=0.05)


def level_noise(n, rng, hz, q):
    """A tick: a grain of noise of one colour."""
    x = s.sweep(rng.normal(size=n), hz, q) * fall(np.arange(n) / SR, n / SR)
    return s.level(s.fade(x, 0.0004, 0.4 * n / SR))
