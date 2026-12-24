"""What build_sounds.py makes sounds with: layers cut from recordings or made here, filtered, bent, laid over each other,
put in a room and brought to one loudness. Everything is mono until the end, in numbers from -1 to 1 at 44.1 kHz.

A layer is described by S (a recording), Sub (a falling low tone), Air (noise swept through a band, the body of a whoosh)
or Ring (the partials of struck metal), and all of them take the same finishing touches (Shape). Nothing is random but
by a seed taken from the sound's name, so building again gives the same files.
"""

import json
import subprocess
import zlib
from dataclasses import dataclass, field

import numpy as np
from scipy import ndimage, signal

RATE = 44100
FFMPEG = 'ffmpeg'
FFPROBE = 'ffprobe'


def db(value):
    return 10.0 ** (value / 20.0)


def to_db(value):
    return 20.0 * np.log10(max(float(value), 1e-9))


def seconds(count):
    return count / RATE


def samples(length):
    return int(round(length * RATE))


# ---- recordings

_READ = {}


def read(path, channels=1, tempo=1.0, start=None, length=None):
    """A recording as numbers, one row a channel; at another speed with its pitch kept when tempo is not 1."""
    key = (str(path), channels, tempo, start, length)
    if key not in _READ:
        command = [FFMPEG, '-v', 'error']
        if start is not None:
            command += ['-ss', str(start)]
        if length is not None:
            command += ['-t', str(length)]
        command += ['-i', str(path)]
        if tempo != 1.0:
            command += ['-af', f'rubberband=tempo={tempo}:transients=mixed:phase=independent']
        command += ['-ac', str(channels), '-ar', str(RATE), '-f', 'f32le', '-']
        done = subprocess.run(command, capture_output=True)
        if done.returncode or not done.stdout:
            raise SystemExit(f'cannot read {path}: {done.stderr.decode(errors="replace")}')
        _READ[key] = np.frombuffer(done.stdout, np.float32).reshape(-1, channels).T.astype(np.float64)
    data = _READ[key]
    return data[0].copy() if channels == 1 else data.copy()


# ---- one layer

@dataclass(kw_only=True)
class Shape:
    """What any layer can be given.

    at      seconds into the sound it starts (or, with peak=True, its loudest moment comes, or with strike=True its
            first hard one, what comes before the sound's own start being cut away)
    gain    decibels, its peak having been brought to full first
    pitch   how fast it runs, as a tape: 0.5 an octave down and twice as long; or [(seconds of the result, speed)...]
    fade    seconds it fades in and out over
    hp, lp  frequencies it is cut below and above
    eq      [(frequency, decibels, width in octaves)...]
    env     [(seconds, decibels)...] drawn over it, straight in decibels between them; it ends where they end
    drive   how hard it is pushed into a soft clip, decibels
    wobble  (times a second, depth) its loudness trembles by, for a growl's flutter
    """

    at: float = 0.0
    peak: bool = False
    strike: bool = False
    gain: float = 0.0
    pitch: object = 1.0
    fade: tuple = (0.002, 0.02)
    hp: float = 0.0
    lp: float = 0.0
    eq: tuple = ()
    env: tuple = ()
    drive: float = 0.0
    wobble: tuple = ()

    def raw(self, take, random):
        raise NotImplementedError

    def render(self, take, random, bend):
        sound = self.raw(take, random)
        speed = self.pitch
        if isinstance(speed, (int, float)):
            speed = speed * bend
            if speed != 1.0:
                sound = tape(sound, speed)
        else:
            sound = tape(sound, [(t, s * bend) for t, s in speed])
        if self.hp:
            sound = cut(sound, self.hp, 'highpass')
        if self.lp:
            sound = cut(sound, self.lp, 'lowpass')
        for frequency, gain, width in self.eq:
            sound = bell(sound, frequency, gain, width)
        top = np.max(np.abs(sound))
        if top > 0:
            sound = sound / top
        if self.drive:
            sound = np.tanh(sound * db(self.drive)) / np.tanh(db(self.drive))
        if self.wobble:
            rate, depth = self.wobble
            t = np.arange(len(sound)) / RATE
            sound = sound * (1.0 - depth * (0.5 + 0.5 * np.sin(2 * np.pi * rate * t)))
        if self.env:
            sound = sound[:samples(self.env[-1][0])]
            t = np.arange(len(sound)) / RATE
            sound = sound * 10.0 ** (np.interp(t, *zip(*self.env)) / 20.0)
        return faded(sound, *self.fade) * db(self.gain)


@dataclass
class S(Shape):
    """A recording, or one of several a variation takes in turn: [(file, (from, to))...], or one of them.

    reverse  runs it backwards, tempo stretches it with its pitch kept
    """

    takes: object
    reverse: bool = field(default=False, kw_only=True)
    tempo: float = field(default=1.0, kw_only=True)

    def list(self):
        return self.takes if isinstance(self.takes, list) else [self.takes]

    def files(self):
        return [t if isinstance(t, str) else t[0] for t in self.list()]

    def raw(self, take, random):
        chosen = self.list()[take % len(self.list())]
        name, span = (chosen, None) if isinstance(chosen, str) else chosen
        sound = read(SOURCES / name, tempo=self.tempo)
        if span:
            sound = sound[samples(span[0] / self.tempo):samples(span[1] / self.tempo)]
        if not len(sound):
            raise SystemExit(f'nothing of {name} in {span}')
        return sound[::-1].copy() if self.reverse else sound


@dataclass
class Sub(Shape):
    """A low tone falling from one frequency to another, gone after length seconds: what a blow is felt by."""

    high: float
    low: float
    length: float
    attack: float = field(default=0.004, kw_only=True)

    def raw(self, take, random):
        t = np.arange(samples(self.length)) / RATE
        frequency = self.low + (self.high - self.low) * np.exp(-t / self.length * 5.0)
        tone = np.sin(2 * np.pi * np.cumsum(frequency) / RATE)
        return tone * np.minimum(1.0, t / self.attack) * np.exp(-t / self.length * 5.0)


@dataclass
class Air(Shape):
    """Noise through a band that moves: [(seconds, frequency)...], width in octaves; loudness by env."""

    length: float
    path: list
    width: float = field(default=1.2, kw_only=True)
    pink: bool = field(default=True, kw_only=True)

    def raw(self, take, random):
        count = samples(self.length)
        white = random.standard_normal(count + 4096)
        spectrum = np.fft.rfft(white)
        if self.pink:
            spectrum /= np.sqrt(np.maximum(np.arange(len(spectrum)), 1.0))
        noise = np.fft.irfft(spectrum, len(white))[:count]
        return swept(noise, self.path, self.width)


@dataclass
class Ring(Shape):
    """Struck metal or glass: partials [(frequency, decibels, seconds to die away)...], each a hair out of tune."""

    partials: list
    length: float

    def raw(self, take, random):
        t = np.arange(samples(self.length)) / RATE
        out = np.zeros(len(t))
        for frequency, gain, dies in self.partials:
            for beat in (1.0, 1.0 + 0.0015 * random.uniform(0.5, 1.5)):
                out += db(gain) * np.exp(-t * 6.9 / dies) * np.sin(
                    2 * np.pi * frequency * beat * t + random.uniform(0, 2 * np.pi))
        return out


# ---- what is done to it

def tape(sound, speed):
    """Played at another speed, or along [(seconds of the result, speed)...]."""
    if isinstance(speed, (int, float)):
        fastest = speed
        count = int(len(sound) / speed)
        where = np.arange(count) * speed
    else:
        times, speeds = zip(*speed)
        fastest = max(speeds)
        longest = int(len(sound) / min(speeds)) + 1
        where = np.cumsum(np.interp(np.arange(longest) / RATE, times, speeds))
        where = where[where < len(sound) - 1]
    if fastest > 1.0:
        sound = cut(sound, 0.47 * RATE / fastest, 'lowpass', 6)
    return ndimage.map_coordinates(sound, [where], order=3, mode='nearest')


def cut(sound, frequency, kind, order=2):
    frequency = min(max(frequency, 10.0), RATE * 0.49)
    return signal.sosfilt(signal.butter(order, frequency, kind, fs=RATE, output='sos'), sound)


def bell(sound, frequency, gain, octaves):
    """One band raised or lowered (the RBJ cookbook's peaking filter)."""
    a = db(gain / 2.0)
    w = 2 * np.pi * frequency / RATE
    alpha = np.sin(w) * np.sinh(np.log(2) / 2 * octaves * w / np.sin(w))
    b = np.array([1 + alpha * a, -2 * np.cos(w), 1 - alpha * a])
    c = np.array([1 + alpha / a, -2 * np.cos(w), 1 - alpha / a])
    return signal.lfilter(b / c[0], c / c[0], sound)


def swept(sound, path, octaves):
    """The band around a moving frequency, over short frames that overlap."""
    size, hop = 1024, 256
    padded = np.pad(sound, (size, size))
    window = np.hanning(size + 1)[:-1]
    frequencies = np.fft.rfftfreq(size, 1 / RATE)
    out = np.zeros(len(padded))
    weight = np.zeros(len(padded))
    times, bands = zip(*path)
    for start in range(0, len(padded) - size, hop):
        middle = np.exp(np.interp((start - size / 2) / RATE, times, np.log(bands)))
        off = np.log2(np.maximum(frequencies, 1.0) / middle) / (octaves / 2)
        frame = np.fft.irfft(np.fft.rfft(padded[start:start + size] * window) * np.exp(-0.5 * off ** 2), size)
        out[start:start + size] += frame * window
        weight[start:start + size] += window ** 2
    return (out / np.maximum(weight, 1e-6))[size:size + len(sound)]


def faded(sound, into, out):
    sound = sound.copy()
    a, b = min(samples(into), len(sound)), min(samples(out), len(sound))
    if a:
        sound[:a] *= np.sin(np.linspace(0, np.pi / 2, a)) ** 2
    if b:
        sound[-b:] *= np.cos(np.linspace(0, np.pi / 2, b)) ** 2
    return sound


def lay(into, sound, at, fade=0.002):
    """sound added to into from at on: of one from before the start of it the rest, faded in over so long."""
    start = samples(at)
    if start < 0:
        sound, start = faded(sound[-start:], fade, 0.0), 0
    need = start + len(sound)
    if need > len(into):
        into = np.pad(into, (0, need - len(into)))
    into[start:need] += sound
    return into


def room(sound, dies, wet, bright, random, before=0.012):
    """The sound with the stone round it answering: seconds to die away, how loud, and how bright the answer is."""
    count = samples(dies * 1.2)
    t = np.arange(count) / RATE
    tail = np.zeros(count)
    for low, high, share in ((80, 400, 1.15), (400, 2000, 1.0), (2000, bright * 2, 0.45)):
        if high <= low:
            continue
        band = signal.sosfilt(
            signal.butter(2, (low, min(high, RATE * 0.45)), 'bandpass', fs=RATE, output='sos'),
            random.standard_normal(count))
        tail += band / (np.std(band) + 1e-9) * np.exp(-t * 6.9 / (dies * share)) * (0.5 if low >= 2000 else 1.0)
    # the first walls, one by one, before it all runs together
    for _ in range(7):
        tail[samples(random.uniform(0.004, 0.06))] += random.choice((-1, 1)) * random.uniform(4, 9)
    tail = cut(tail, bright, 'lowpass')
    tail /= np.sqrt(np.sum(tail ** 2))
    answer = signal.fftconvolve(sound, np.concatenate([np.zeros(samples(before)), tail]))
    out = np.pad(sound, (0, len(answer) - len(sound)))
    return out + answer * db(wet)


def loop(sound, length, across):
    """length seconds that run on into themselves: what comes after the end laid over the start as that comes in."""
    body, over = samples(length), samples(across)
    if len(sound) < body + over:
        raise SystemExit(f'{seconds(len(sound)):.2f} s cannot loop over {length} s with {across} s to cross')
    out = sound[:body].copy()
    turn = np.linspace(0, np.pi / 2, over)
    out[:over] = out[:over] * np.sin(turn) + sound[body:body + over] * np.cos(turn)
    return out


def unclicked(sound):
    """A loop begun where it is quietest as it crosses zero: from anywhere else it would come in with a click."""
    crossings = np.nonzero((sound[:-1] <= 0) & (sound[1:] > 0))[0] + 1
    around = ndimage.maximum_filter1d(np.abs(sound), samples(0.004), mode='wrap')
    return np.roll(sound, -crossings[np.argmin(around[crossings])])


# ---- how loud it is

def weighted(sound):
    """As the ear weighs it (ITU-R BS.1770's two filters, at 44.1 kHz)."""
    shelf = ([1.5308412300, -2.6509799951, 1.1690790799], [1.0, -1.6636551132, 0.7125954280])
    high = ([1.0, -2.0, 1.0], [1.0, -1.9891696736, 0.9891990357])
    return signal.lfilter(*high, signal.lfilter(*shelf, sound))


def loudness(sound, window=0.2):
    """Of the loudest window: what a short sound is as loud as, in the LUFS scale."""
    power = weighted(sound) ** 2
    size = min(samples(window), len(power))
    total = np.concatenate([[0.0], np.cumsum(power)])
    # a sound shorter than the window is as loud as the whole window it does not fill
    loudest = np.max(total[size:] - total[:-size]) / samples(window)
    return -0.691 + 10 * np.log10(loudest + 1e-12)


def limited(sound, ceiling=-1.0, ahead=0.003):
    """Nothing over the ceiling: turned down shortly before each peak and back up after."""
    top = db(ceiling)
    size = samples(ahead) | 1
    need = np.minimum(1.0, top / np.maximum(np.abs(sound), 1e-9))
    held = ndimage.minimum_filter1d(need, size * 2 + 1)
    smooth = signal.fftconvolve(held, np.hanning(size) / np.sum(np.hanning(size)), mode='same')
    return sound * np.minimum(smooth, 1.0)


def mastered(sound, target, ceiling=-1.0):
    """Brought to a loudness; a peak that is in the way is limited, by six decibels at most."""
    sound = cut(sound, 24.0, 'highpass')
    gain = target - loudness(sound)
    gain = min(gain, ceiling + 6.0 - to_db(np.max(np.abs(sound))))
    return limited(sound * db(gain), ceiling)


def ended(sound, floor=-58.0, out=0.03):
    """Cut where it has died away, and closed."""
    envelope = ndimage.maximum_filter1d(np.abs(sound), samples(0.02))
    heard = np.nonzero(envelope > db(floor))[0]
    end = heard[-1] + 1 if len(heard) else len(sound)
    return faded(sound[:end], 0.0, out)


# ---- a whole sound

@dataclass
class Sound:
    """layers        what it is made of
    variations    how many files of it: each takes the next of every layer's takes, a little higher or lower
    loud          its loudness (loudness above)
    space         (seconds, decibels, brightness) of the room it is in, or None
    bend          how far a variation's pitch may be off, in semitones
    looped        (seconds, seconds to cross) when it runs on into itself
    volume, pitches, reach   what sounds.json says of it: how loud, at which pitches besides its own, and how many
                  blocks away it is last heard (16 for most of Minecraft's)
    """

    layers: list
    variations: int = 3
    loud: float = -16.0
    space: object = None
    bend: float = 0.4
    looped: object = None
    volume: float = 1.0
    pitches: tuple = ()
    reach: int = 24
    out: float = 0.03

    def files(self):
        return [name for layer in self.layers if isinstance(layer, S) for name in layer.files()]

    def render(self, name, take):
        random = np.random.default_rng(zlib.crc32(f'{name}/{take}'.encode()))
        out = np.zeros(1)
        for layer in self.layers:
            bend = 2.0 ** (random.uniform(-self.bend, self.bend) / 12.0) if self.bend else 1.0
            sound = layer.render(take, random, bend)
            at = layer.at
            if layer.peak:
                smooth = ndimage.uniform_filter1d(np.abs(sound), samples(0.01))
                at -= seconds(int(np.argmax(smooth)))
            elif layer.strike:
                smooth = ndimage.uniform_filter1d(np.abs(sound), samples(0.002))
                at -= max(0.0, seconds(int(np.argmax(smooth > 0.4 * np.max(smooth)))) - 0.003)
            out = lay(out, sound, at, 0.6 * layer.at if layer.peak else 0.002)
        if self.space:
            out = room(out, *self.space, random)
        if self.looped:
            # mastered with itself on either side, so that the filters run through the turn as they do elsewhere
            once = loop(out, *self.looped)
            return unclicked(mastered(np.tile(once, 3), self.loud)[len(once):2 * len(once)])
        return ended(mastered(out, self.loud), out=self.out)


# ---- music

@dataclass
class Cut:
    """So much of a piece of music, as it is: from and to in seconds of it, put at so many seconds of the track."""

    file: str
    span: tuple
    at: float = 0.0
    gain: float = 0.0
    fade: tuple = (0.004, 0.02)


@dataclass
class Track:
    """pieces      the cuts it is put together from, laid over each other
    gain        decibels on the whole of it; the pieces are masters already
    looped      (seconds, seconds to cross) when it runs on into itself, or None
    fade        seconds it comes in and goes out over
    """

    pieces: list
    gain: float = -7.0
    looped: object = None
    fade: tuple = (0.004, 0.02)
    quality: float = 5

    def files(self):
        return [piece.file for piece in self.pieces]

    def render(self):
        sides = [np.zeros(1), np.zeros(1)]
        for piece in self.pieces:
            both = read(SOURCES / piece.file, channels=2)[:, samples(piece.span[0]):samples(piece.span[1])]
            for side in (0, 1):
                sides[side] = lay(sides[side], faded(both[side], *piece.fade) * db(piece.gain), piece.at)
        if self.looped:
            sides = [loop(side, *self.looped) if self.looped[1] else side[:samples(self.looped[0])] for side in sides]
        else:
            sides = [faded(side, *self.fade) for side in sides]
        # the same for both sides, so that nothing moves from one to the other
        return np.stack(sides) * db(self.gain)


def programme(both):
    """How loud a whole piece is, its silences left out (BS.1770's integrated loudness)."""
    power = sum(weighted(side) ** 2 for side in both)
    size, hop = samples(0.4), samples(0.1)
    total = np.concatenate([[0.0], np.cumsum(power)])
    at = np.arange(0, max(1, len(power) - size), hop)
    blocks = (total[np.minimum(at + size, len(power))] - total[at]) / size
    loud = -0.691 + 10 * np.log10(blocks + 1e-12)
    heard = loud > -70
    if not heard.any():
        return -70.0
    gate = -0.691 + 10 * np.log10(np.mean(blocks[heard])) - 10
    return -0.691 + 10 * np.log10(np.mean(blocks[loud > max(gate, -70)]))


def write(sound, path, quality=5, channels=1):
    path.parent.mkdir(parents=True, exist_ok=True)
    data = np.atleast_2d(sound).T.astype(np.float32).tobytes()
    subprocess.run([FFMPEG, '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', str(channels), '-i', '-',
                    '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', str(quality), str(path)], input=data, check=True)


def described(path):
    """What ffprobe says of a file."""
    done = subprocess.run([FFPROBE, '-v', 'error', '-show_format', '-show_streams', '-of', 'json', str(path)],
                          capture_output=True, check=True)
    return json.loads(done.stdout)


SOURCES = None
