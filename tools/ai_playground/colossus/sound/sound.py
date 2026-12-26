"""What everything here is made with: reading recordings, filters, amplifiers, rooms and levels.

A sound is a float array at 44.1 kHz, mono as (n,) and stereo as (n, 2).
"""
import glob
import hashlib
import os
import subprocess
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', '..'))
WORK = os.path.join(ROOT, 'tmp', 'showcase', 'colossus', 'sound')
# the others belong to other examples: what they have fetched already is only read
DOWNLOADS = tuple(os.path.join(ROOT, 'tmp', 'showcase', *name) for name in (
    ('colossus', 'sound', 'downloads'), ('gravity', 'downloads'), ('band', 'downloads')))
CACHE = os.path.join(WORK, 'cache')
sys.dont_write_bytecode = True
os.environ.setdefault('NUMBA_CACHE_DIR', os.path.join(CACHE, 'numba'))

import numpy as np
from numba import njit
from scipy.signal import fftconvolve, resample_poly, sosfilt

SR = 44100
TAU = 2 * np.pi


# ---- time and level

def count(seconds):
    return int(round(seconds * SR))


def clock(seconds):
    return np.arange(count(seconds)) / SR


def db(gain):
    return 10 ** (gain / 20)


def to_db(x):
    return 20 * np.log10(np.maximum(x, 1e-9))


def ease(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def level(x):
    return x / (np.max(np.abs(x)) + 1e-12)


def fall(t, t60):
    return np.exp(-6.908 * np.maximum(t, 0) / t60)


def midi_hz(note):
    return 440.0 * 2 ** ((np.asarray(note, float) - 69) / 12)


def lay(out, sound, at, gain=1.0):
    """Adds `sound` to `out` from sample `at` on; what hangs over an end is dropped."""
    first = int(at)
    skip = max(0, -first)
    n = min(len(sound), len(out) - first) - skip
    if n > 0:
        out[first + skip:first + skip + n] += gain * sound[skip:skip + n]
    return out


def pan(x, where):
    """A mono sound placed from -1 (left) to 1 (right), equally loud everywhere."""
    a = (where + 1) * np.pi / 4
    return np.stack([x * np.cos(a), x * np.sin(a)], 1) * np.sqrt(2)


def width(x, amount):
    """Narrows (0 is mono) or widens a stereo sound."""
    mid = x.mean(1, keepdims=True)
    return mid + (x - mid) * amount


def fade(x, begin=0.0, end=0.0):
    """Smooth ends, in seconds."""
    x = x.copy()
    shape = (-1,) + (1,) * (x.ndim - 1)
    a, b = min(count(begin), len(x)), min(count(end), len(x))
    if a:
        x[:a] *= ease(np.arange(a) / a).reshape(shape)
    if b:
        x[-b:] *= ease(np.arange(b)[::-1] / b).reshape(shape)
    return x


# ---- reading recordings

def files(pattern):
    """The recordings of a pattern like 'vsco/Strings/Harp/*.wav', as paths for `read`."""
    found = {}
    for folder in DOWNLOADS:
        for path in glob.glob(os.path.join(glob.escape(folder), *pattern.split('/')), recursive=True):
            found[os.path.relpath(path, folder).replace(os.sep, '/')] = path
    if not found:
        sys.exit(f'no recordings at {pattern}\nrun: python -I tools/ai_playground/colossus/sound/fetch.py')
    return sorted(found)


def read(path, channels=None):
    """A recording as (n, channels), kept decoded in the cache."""
    key = hashlib.sha1(path.encode()).hexdigest()[:20]
    kept = os.path.join(CACHE, 'pcm', key + '.npy')
    if os.path.exists(kept):
        x = np.load(kept)
    else:
        full = next((p for p in (os.path.join(d, *path.split('/')) for d in DOWNLOADS) if os.path.exists(p)), None)
        if not full:
            sys.exit(f'missing recording {path}\nrun: python -I tools/ai_playground/colossus/sound/fetch.py')
        n = int(subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'a:0', '-show_entries', 'stream=channels',
                                '-of', 'csv=p=0', full], capture_output=True, text=True, check=True).stdout.split(',')[0])
        raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', full, '-map', '0:a:0', '-f', 'f32le', '-ar', str(SR), '-'],
                             capture_output=True, check=True).stdout
        x = np.frombuffer(raw, '<f4').reshape(-1, n)
        os.makedirs(os.path.dirname(kept), exist_ok=True)
        part = f'{kept}.{os.getpid()}.npy'
        np.save(part, x)
        try:
            os.replace(part, kept)
        except PermissionError:
            # another process was quicker and is reading it
            os.remove(part)
    x = x.astype(np.float64)
    if channels == 1:
        return x.mean(1)
    if channels == 2 and x.shape[1] == 1:
        return np.repeat(x, 2, 1)
    return x


def onset(x, share=0.12, within=0.25):
    """The sample where a struck sound begins: first above `share` of the loudest in its first moments."""
    m = np.abs(x if x.ndim == 1 else x.mean(1))
    m = np.convolve(m[:count(within)], np.ones(32) / 32, 'same')
    return int(max(0, np.argmax(m > share * m.max()) - 24))


# ---- filters: second order each, from the usual cookbook

def _biquad(kind, f, q=0.7071, gain=0.0):
    w = TAU * min(f, 0.49 * SR) / SR
    c, s = np.cos(w), np.sin(w)
    a = s / (2 * q)
    g = 10 ** (gain / 40)
    if kind == 'low':
        b, d = [(1 - c) / 2, 1 - c, (1 - c) / 2], [1 + a, -2 * c, 1 - a]
    elif kind == 'high':
        b, d = [(1 + c) / 2, -1 - c, (1 + c) / 2], [1 + a, -2 * c, 1 - a]
    elif kind == 'band':
        b, d = [a, 0, -a], [1 + a, -2 * c, 1 - a]
    elif kind == 'peak':
        b, d = [1 + a * g, -2 * c, 1 - a * g], [1 + a / g, -2 * c, 1 - a / g]
    elif kind == 'lowshelf':
        r = 2 * np.sqrt(g) * a
        b = [g * (g + 1 - (g - 1) * c + r), 2 * g * (g - 1 - (g + 1) * c), g * (g + 1 - (g - 1) * c - r)]
        d = [g + 1 + (g - 1) * c + r, -2 * (g - 1 + (g + 1) * c), g + 1 + (g - 1) * c - r]
    elif kind == 'highshelf':
        r = 2 * np.sqrt(g) * a
        b = [g * (g + 1 + (g - 1) * c + r), -2 * g * (g - 1 + (g + 1) * c), g * (g + 1 + (g - 1) * c - r)]
        d = [g + 1 - (g - 1) * c + r, 2 * (g - 1 - (g + 1) * c), g + 1 - (g - 1) * c - r]
    else:
        raise ValueError(kind)
    return np.array([*b, *d]) / d[0]


def eq(x, *steps):
    """Filters in a row: ('high', 80), ('peak', 3000, 1.2, 4), ('low', 9000), ('highshelf', 6000, 0.7, -3)..."""
    return sosfilt(np.array([_biquad(*step) for step in steps]), x, axis=0)


def minimum(points, size=2048, ripple=0.0, seed=0):
    n = size * 8
    f = np.fft.rfftfreq(n, 1 / SR)
    hz = np.array(sorted(points))
    curve = np.interp(np.log(np.maximum(f, 1)), np.log(hz), [points[h] for h in hz])
    if ripple:
        # the many small dips of a real loudspeaker in front of a microphone
        rng = np.random.default_rng(seed)
        marks = np.exp(np.linspace(np.log(60), np.log(16000), 70))
        curve += np.interp(np.log(np.maximum(f, 1)), np.log(marks), rng.normal(0, ripple, 70))
    log = curve * np.log(10) / 20
    cep = np.fft.irfft(log, n)
    cep[1:n // 2] *= 2
    cep[n // 2 + 1:] = 0
    h = np.fft.irfft(np.exp(np.fft.rfft(cep, n)), n)[:size]
    return h * ease((size - np.arange(size)) / (0.25 * size))


def convolve(x, h):
    if x.ndim == 1:
        return fftconvolve(x, h)[:len(x)]
    if h.ndim == 1:
        return np.stack([fftconvolve(x[:, k], h)[:len(x)] for k in range(x.shape[1])], 1)
    return np.stack([fftconvolve(x[:, k], h[:, k])[:len(x)] for k in range(2)], 1)


@njit(cache=True)
def _sweep(x, f, q, kind):
    out = np.empty(len(x))
    a = b = 0.0
    for i in range(len(x)):
        g = np.tan(np.pi * min(max(f[i], 15.0), 18000.0) / 44100)
        k = 1 / q[i]
        h = (x[i] - (g + k) * a - b) / (1 + g * (g + k))
        band = g * h + a
        a = g * h + band
        low = g * band + b
        b = g * band + low
        out[i] = low if kind == 0 else k * band if kind == 1 else h
    return out


def sweep(x, hz, q=1.0, kind='band'):
    """A filter whose frequency (and sharpness) moves: numbers, or arrays as long as the sound."""
    whole = lambda v: np.ascontiguousarray(np.broadcast_to(v, len(x)), float)
    return _sweep(np.ascontiguousarray(x, float), whole(hz), whole(q), ('low', 'band', 'high').index(kind))


def line(n, *points, bent=False):
    """A curve through (seconds, value) points, `n` samples long; `bent` goes by ratios, as pitch does."""
    at, value = np.array(points, float).T
    t = np.arange(n) / SR
    return np.exp(np.interp(t, at, np.log(value))) if bent else np.interp(t, at, value)


# ---- loops: made on a ring, so that the end is the beginning

def ring_noise(n, points, rng):
    """Noise with a spectrum {Hz: dB} that comes round to itself after `n` samples."""
    f = np.fft.rfftfreq(n, 1 / SR)
    hz = np.array(sorted(points))
    curve = db(np.interp(np.log(np.maximum(f, 1)), np.log(hz), [points[h] for h in hz]))
    x = np.fft.irfft(curve * np.exp(1j * rng.uniform(0, TAU, len(f))) * rng.rayleigh(1, len(f)), n)
    return x / np.sqrt(np.mean(x ** 2))


def ring_lay(out, sound, at, gain=1.0):
    """As `lay`, but what hangs over the end is heard at the beginning."""
    np.add.at(out, (int(at) + np.arange(len(sound))) % len(out), gain * sound)
    return out


def ring_eq(x, *steps):
    """Filters a loop as if it had been running for ever."""
    k = max(1, int(np.ceil(1.5 * SR / len(x))))
    whole = np.concatenate([x] * (k + 1))
    return eq(whole, *steps)[-len(x):]


def ring_convolve(x, h):
    """A loop in a room: the tail of its end is in its beginning."""
    k = max(1, int(np.ceil(len(h) / len(x))))
    return convolve(np.concatenate([x] * (k + 1)), h)[-len(x):]


def looped(x, n, over):
    """`n` samples out of a steady recording, whose end runs on into its beginning for `over` samples."""
    y = x[:n + over].copy()
    a = np.linspace(0, 1, over)
    shape = (-1,) + (1,) * (x.ndim - 1)
    y[:over] = x[:over] * np.sin(a * np.pi / 2).reshape(shape) + x[n:n + over] * np.cos(a * np.pi / 2).reshape(shape)
    return y[:n]


def longer(x, n, over=0.12):
    """Exactly n samples of a recording: too short, it is played again and again, each time faded into the next."""
    if len(x) >= n:
        return x[:n]
    m = min(count(over), len(x) // 4)
    a = np.linspace(0, np.pi / 2, m).reshape((-1,) + (1,) * (x.ndim - 1))
    ring = np.concatenate([x[-m:] * np.cos(a) + x[:m] * np.sin(a), x[m:-m]])
    out = np.concatenate([x[:-m], *[ring] * (n // len(ring) + 1)])
    return out[:n]


# ---- playing a recording at any speed

@njit(cache=True, fastmath=True)
def _sinc_table(taps, steps):
    table = np.empty((steps + 1, 2 * taps))
    for s in range(steps + 1):
        for k in range(2 * taps):
            d = k - taps + 1 - s / steps
            w = 0.5 + 0.5 * np.cos(np.pi * d / taps) if abs(d) < taps else 0.0
            table[s, k] = w * (np.sin(np.pi * d) / (np.pi * d) if abs(d) > 1e-9 else 1.0)
    return table


_TABLE = _sinc_table(12, 512)


@njit(cache=True, fastmath=True)
def _warp(x, at, table):
    taps, steps = table.shape[1] // 2, table.shape[0] - 1
    out = np.zeros(len(at))
    for i in range(len(at)):
        p = at[i]
        k = int(np.floor(p))
        if k < -taps or k > len(x) + taps:
            continue
        s = (p - k) * steps
        j = int(s)
        r = s - j
        v = 0.0
        for m in range(2 * taps):
            q = k + m - taps + 1
            if 0 <= q < len(x):
                v += x[q] * (table[j, m] * (1 - r) + table[min(j + 1, steps), m] * r)
        out[i] = v
    return out


def warp(x, at):
    """Reads mono `x` at the fractional sample positions `at`."""
    return _warp(np.ascontiguousarray(x, float), np.ascontiguousarray(at, float), _TABLE)


def respeed(x, ratio, n):
    """`n` samples of `x` played `ratio` times as fast; `ratio` may be an array that changes with time."""
    top = float(np.max(ratio))
    if top > 1.03:
        x = eq(x, ('low', 20000 / top, 0.54), ('low', 20000 / top, 1.31)) if x.ndim == 1 else \
            eq(x, ('low', 20000 / top, 0.54), ('low', 20000 / top, 1.31))
    at = np.arange(n) * ratio if np.ndim(ratio) == 0 else np.concatenate([[0], np.cumsum(ratio[:n - 1])])
    if x.ndim == 1:
        return warp(x, at)
    return np.stack([warp(x[:, k], at) for k in range(x.shape[1])], 1)


# ---- level over time

@njit(cache=True)
def _follow(x, up, down):
    out = np.empty(len(x))
    v = 0.0
    for i in range(len(x)):
        a = up if x[i] > v else down
        v += a * (x[i] - v)
        out[i] = v
    return out


def follow(x, attack, release):
    """How loud a sound is as time goes, rising within `attack` and falling within `release` seconds."""
    return _follow(np.abs(x) if x.ndim == 1 else np.max(np.abs(x), 1), 1 - np.exp(-1 / (attack * SR)),
                   1 - np.exp(-1 / (release * SR)))


def press(x, threshold, ratio, attack=0.005, release=0.1, knee=6.0, makeup=0.0, key=None, mix=1.0):
    """A compressor; levels in dB. `key` is what it listens to, if not the sound itself."""
    e = to_db(follow(x if key is None else key, attack, release))
    over = e - threshold
    cut = np.where(over < -knee / 2, 0, np.where(over > knee / 2, over, (over + knee / 2) ** 2 / (2 * knee)))
    gain = db(-cut * (1 - 1 / ratio) + makeup)
    if x.ndim == 2:
        gain = gain[:, None]
    return x * (mix * gain + (1 - mix))


def bend(x, drive, lean=0.0, times=4):
    """Soft overdrive, worked out at several times the rate so that it doesn't fold; `lean` makes it one-sided."""
    y = resample_poly(x, times, 1, axis=0)
    y = np.tanh(drive * y + lean) - np.tanh(lean)
    return resample_poly(y, 1, times, axis=0)[:len(x)]


# ---- rooms

def room(seed, t60=0.9, size=1.0, bright=6500, early=0.6, before=0.008):
    """The answer of a room, both sides: a few walls, then a tail that loses its highs first."""
    rng = np.random.default_rng(seed)
    n = count(before + 1.15 * t60)
    out = np.zeros((n, 2))
    t = np.arange(n) / SR - before
    for side in range(2):
        tail = np.zeros(n)
        edges = np.array([0, 180, 400, 900, 2000, 4500, 9500, 20000])
        noise = np.fft.rfft(rng.normal(size=n))
        f = np.fft.rfftfreq(n, 1 / SR)
        for k in range(len(edges) - 1):
            centre = max(120, np.sqrt(max(edges[k], 60) * edges[k + 1]))
            hill = np.interp(np.log(np.maximum(f, 1)), np.log([max(1, edges[k] * 0.8), max(2, edges[k] * 1.2), edges[k + 1] * 0.8,
                                                              edges[k + 1] * 1.2]), [0 if k else 1, 1, 1, 0])
            band = np.fft.irfft(noise * hill, n)
            tail += band * fall(t, t60 / (1 + (centre / bright) ** 1.4)) * (0.55 if centre < 180 else 1)
        tail *= ease(t / (0.02 * size)) * (t > 0)
        tail /= np.sqrt(np.sum(tail ** 2))
        walls = np.zeros(n)
        for k in range(9):
            d = before + size * rng.uniform(0.002, 0.045) * (0.5 + k / 9)
            walls[count(d)] += rng.choice([-1, 1]) * rng.uniform(0.5, 1) / (1 + 0.25 * k)
        walls = eq(walls, ('low', 6500))
        walls /= np.sqrt(np.sum(walls ** 2))
        out[:, side] = tail + early * walls
    out = eq(out, ('high', 140))
    return out / np.sqrt(np.sum(out ** 2) / 2)


def echo(x, seconds, back=0.35, times=5, dark=3200, cross=True):
    """A delay whose repeats get darker and change sides."""
    out = np.zeros_like(x)
    turn = x
    for k in range(times):
        turn = eq(turn, ('low', dark), ('high', 180)) * (back if k else 1)
        turn = np.concatenate([np.zeros((count(seconds), 2)), turn])[:len(x)]
        if cross:
            turn = turn[:, ::-1]
        out += turn
    return out


# ---- the balance of lows and highs, by measurement

THIRDS = 1000 * 2 ** (np.arange(-14, 13) / 3)


# ---- how loud it is, after ITU-R BS.1770

def loudness(x):
    """Integrated loudness in LUFS."""
    if len(x) < count(0.42):
        x = np.concatenate([x, np.zeros((count(0.42) - len(x), *x.shape[1:]))])
    y = weighed(x)
    y = y[:, None] if y.ndim == 1 else y
    step = 4800
    power = np.add.reduceat(np.sum(y ** 2, 1), np.arange(0, len(y) - step + 1, step))[:len(y) // step] / step
    blocks = np.convolve(power, np.ones(4) / 4, 'valid')
    lufs = -0.691 + 10 * np.log10(blocks + 1e-12)
    kept = blocks[lufs > -70]
    if not len(kept):
        return -99.0
    gate = -0.691 + 10 * np.log10(kept.mean()) - 10
    return float(-0.691 + 10 * np.log10(blocks[(lufs > gate) & (lufs > -70)].mean()))


def weighed(x):
    """The sound as the ear weighs it, the first half of BS.1770, at 48 kHz."""
    y = resample_poly(x, 160, 147, axis=0)
    y = sosfilt(np.array([[1.53512485958697, -2.69169618940638, 1.19839281085285, 1, -1.69065929318241, 0.73248077421585]]), y, axis=0)
    return sosfilt(np.array([[1.0, -2.0, 1.0, 1, -1.99004745483398, 0.99007225036621]]), y, axis=0)


def moment(x, seconds=0.4):
    """The loudest moment in LUFS: what tells how loud a short sound is, however much silence follows."""
    y = weighed(x)
    power = y ** 2 if y.ndim == 1 else np.sum(y ** 2, 1)
    n = int(48000 * seconds)
    total = np.concatenate([[0], np.cumsum(np.concatenate([np.zeros(n), power, np.zeros(n)]))])
    return float(-0.691 + 10 * np.log10((total[n:] - total[:-n]).max() / n + 1e-12))


def true_peak(x):
    return float(np.max(np.abs(resample_poly(x, 4, 1, axis=0))))


@njit(cache=True)
def _hold(gain, n):
    """The lowest gain within the next `n` samples."""
    out = np.empty(len(gain))
    queue = np.empty(len(gain), np.int64)
    head = tail = 0
    for i in range(len(gain) - 1, -1, -1):
        while tail > head and gain[queue[tail - 1]] >= gain[i]:
            tail -= 1
        queue[tail] = i
        tail += 1
        while queue[head] > i + n:
            head += 1
        out[i] = gain[queue[head]]
    return out


def ceiling(x, top, ahead=0.0025, release=0.09):
    """The gain over time that keeps the true peaks of `x` under `top`. Being a gain it can be given to each stem alike,
    and the stems then add up to the limited song."""
    y = np.abs(resample_poly(x, 4, 1, axis=0))
    y = y if y.ndim == 1 else y.max(1)
    y = y[:len(x) * 4].reshape(-1, 4).max(1)
    need = np.minimum(1, top / np.maximum(y, 1e-9))
    n = count(ahead)
    low = _hold(need, n)
    # recovering slowly, then smoothed over the time it looks ahead
    slow = 1 - _follow(1 - low, 1.0, 1 - np.exp(-1 / (release * SR)))
    box = np.ones(n) / n
    padded = np.concatenate([np.full(n, slow[0]), slow])
    return np.convolve(padded, box, 'full')[n:n + len(slow)]


def master(x, loud, top=-3.0, shave=3.0, release=0.05):
    """Brings a short sound to a loudness (its loudest 0.4 s, in LUFS) without its peaks going over `top` dBFS. The highest
    `shave` dB of its peaks are rounded off, which is heard as weight; the rest is held by a gain that looks ahead."""
    x = level(fade(eq(x, ('high', 24)), 0.0002, min(0.02, 0.1 * len(x) / SR)))
    gain = db(loud - moment(x))
    for _ in range(14):
        y = gain * x
        high = np.max(np.abs(y)) / db(top)
        if high > 1:
            # as much as is over, but not more than allowed, goes into the rounding
            round_off = min(high, db(shave))
            top_in = db(top) * round_off
            hold = ceiling(y, top_in, 0.0015, release)
            y = y * (hold if y.ndim == 1 else hold[:, None])
            bent = max(1e-3, 1.3 * min(1.0, to_db(round_off) / 2.0))
            y = db(top) * np.tanh(y / top_in * bent) / np.tanh(bent)
        off = loud - moment(y)
        if abs(off) < 0.1:
            break
        gain *= db(off)
    over = true_peak(y) / db(top + 0.4)
    return y / max(1.0, over)


# ---- files

def encode(x, path, quality=5):
    channels = 1 if x.ndim == 1 else x.shape[1]
    os.makedirs(os.path.dirname(path), exist_ok=True)
    page = str(int(min(1e6, len(x) / SR / 3 * 1e6)))
    subprocess.run(['ffmpeg', '-y', '-hide_banner', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', str(channels),
                    '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis',
                    '-q:a', str(quality), '-page_duration', page, path], input=x.astype('<f4').tobytes(), check=True)


def decode(path, channels):
    raw = subprocess.run(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-i', path, '-f', 'f32le', '-ac', str(channels), '-'],
                         capture_output=True, check=True).stdout
    x = np.frombuffer(raw, '<f4').astype(float)
    return x if channels == 1 else x.reshape(-1, channels)


# ---- which note it is

@njit(cache=True, fastmath=True)
def _yin(x, first, window, low, high):
    """The period around sample `first`, as (samples, how unsure from 0)."""
    d = np.zeros(high + 2)
    for lag in range(1, high + 2):
        v = 0.0
        for i in range(window):
            e = x[first + i] - x[first + i + lag]
            v += e * e
        d[lag] = v
    total = 0.0
    c = np.ones(high + 2)
    for lag in range(1, high + 2):
        total += d[lag]
        c[lag] = d[lag] * lag / (total + 1e-20)
    best = -1
    for lag in range(low, high + 1):
        if c[lag] < 0.12:
            best = lag
            while best < high and c[best + 1] < c[best]:
                best += 1
            break
    if best < 0:
        best = low + int(np.argmin(c[low:high + 1]))
    a, b, e = d[best - 1], d[best], d[best + 1]
    bow = a - 2 * b + e
    return best + (0.5 * (a - e) / bow if bow > 0 else 0.0), c[best]


def pitch(x, low=30.0, high=1500.0, hop=0.01, window=None):
    """The melody of a mono sound: (seconds, midi notes, how unsure)."""
    longest = int(SR / low)
    window = window or max(1024, longest)
    x = np.ascontiguousarray(x, float)
    firsts = np.arange(0, len(x) - window - longest - 3, max(1, count(hop)))
    out = np.array([_yin(x, i, window, max(2, int(SR / high)), longest) for i in firsts]).reshape(-1, 2)
    return (firsts + window / 2) / SR, 69 + 12 * np.log2(SR / np.maximum(out[:, 0], 1) / 440), out[:, 1]


NAMES = {'c': 0, 'd': 2, 'e': 4, 'f': 5, 'g': 7, 'a': 9, 'b': 11}


def note(name):
    """C4 is 60; sharps as # and flats as b."""
    step = NAMES[name[0].lower()] + name.count('#') - name[1:].count('b')
    return step + 12 * (int(name.lstrip('ABCDEFGabcdefg#')) + 1)
