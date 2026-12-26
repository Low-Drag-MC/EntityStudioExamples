"""The band of the bottle: each player turns a list of notes into sound, from recordings of single notes.

Notes are (seconds, length, midi, velocity). Everything is laid into a ring of n samples: what rings past the end of a loop is heard at its
beginning. For what does not loop, `shot` gives a ring so long that nothing comes round. Everything random comes from a seed.
"""
import os
import re

import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq

VSCO, VCSL = 'vsco/', 'vcsl/'
FRAME = VCSL + 'Membranophones/Struck Membranophones/Frame Drum/'


# ---- recordings of single notes

class Sampler:
    """Recordings named after their notes; every one is tuned, levelled and begun at its attack. Some libraries call the C of 262 Hz C3:
    for them `octaves` is 1. `want` picks files by name. `bars` are glasses and glockenspiels, whose tones are no whole multiples of each
    other; `named` takes the name for the pitch, where many bows shake and there is no one pitch to be found."""

    def __init__(self, pattern, want=None, octaves=0, bars=False, named=False):
        self.rows, self.bars, self.named = {}, bars, named
        for path in s.files(pattern):
            name = os.path.basename(path)
            found = re.search(r'(?:^|[_ ])([A-Ga-g][#b]?)(-?\d)(?:_|\.)', name)
            if found and (want is None or re.search(want, name)):
                self.rows.setdefault(s.note(found.group(1) + found.group(2)) + 12 * octaves, []).append(path)
        self.used, self.ready = {}, {}

    def get(self, midi):
        near = min(self.rows, key=lambda m: (abs(m - midi - 0.1), m))
        k = self.used[near] = self.used.get(near, -1) + 1
        path = self.rows[near][k % len(self.rows[near])]
        if path not in self.ready:
            x = s.read(path, 2)
            x = x[s.onset(x, 0.12):]
            m = x.mean(1)
            body = m[:count(0.35)] if len(m) < count(1.3) else m[count(0.1):count(1.2)]
            self.ready[path] = s.fade(x / (np.sqrt(np.mean(body ** 2)) + 1e-9) * 0.1, 0.0006), near if self.named else tuned(m, near, self.bars)
        return self.ready[path]


def tuned(m, near, bars=False):
    """The real pitch of a recording, looked for within 0.7 of a semitone of its name: from its period, where that is clear, or else from
    its spectrum."""
    hz = s.midi_hz(near)
    if not bars:
        _, midi, unsure = s.pitch(np.pad(m[count(0.08):count(1.2)], (0, 4000)), hz * 0.8, hz * 1.25, 0.02, max(800, int(4 * SR / hz)))
        sure = midi[(unsure < 0.1) & (np.abs(midi - near) < 0.75)]
        if len(sure) > 5:
            return float(np.median(sure))
    m = m[count(0.05):count(1.05)]
    if len(m) < count(0.15):
        m = np.pad(m, (0, count(0.15) - len(m)))
    size = 1 << 17
    a = np.abs(np.fft.rfft(m * np.hanning(len(m)), size))
    grid = np.fft.rfftfreq(size, 1 / SR)
    off = np.linspace(-0.7, 0.7, 141)
    score = np.zeros(len(off))
    for part in range(1, 2 if bars else 7):
        f = part * s.midi_hz(near + off)
        if f[-1] < 9000:
            band = (grid > f[0] * 0.98) & (grid < f[-1] * 1.02)
            score += np.interp(f, grid, a) / (a[band].max() + 1e-12) * np.sqrt(a[band].max())
    return near + float(off[np.argmax(score)])


def ring(what, x):
    """Something with a memory, like a compressor, over a ring: it has heard the end before it hears the beginning."""
    lead = min(len(x), count(3.0))
    return what(np.concatenate([x[-lead:], x]))[lead:]


def longer(x, need, begin=0.35):
    """A held note made long enough: its middle is played again, joined over a third of a second and more."""
    need = int(need)
    while len(x) < need:
        over = min(count(0.6), len(x) // 5)
        end = len(x) - count(0.5) if len(x) > count(3) else len(x) - count(0.02)
        tail = x[int(end * begin):end]
        a = np.linspace(0, np.pi / 2, over)[:, None]
        x = np.concatenate([x[:end - over], x[end - over:end] * np.cos(a) + tail[:over] * np.sin(a), tail[over:]])
    return x


# ---- plucked and struck

def play(sampler, notes, n, seed, release=0.12, dies=None, loose=0.008, dark=0.0, bright=0.0, power=1.4, spread=0.0, attack=0.0008):
    """Guitar, harp, double bass, glockenspiel. A soft pluck is a dark one: `dark` takes highs (dB above 1.8 kHz) from it. `dies` damps them all.
    `spread` sets low notes left and high ones right, as in front of a harp."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        x, base = sampler.get(midi)
        ratio = 2 ** ((midi - base) / 12)
        size = min(count(length + release), int(len(x) / ratio) - 64)
        y = s.respeed(x, ratio, size)
        y = s.fade(y, attack, min(release, 0.8 * size / SR))
        if dies:
            y = y * s.fall(np.arange(size) / SR, dies)[:, None]
        if dark or bright:
            y = eq(y, ('highshelf', 1800, 0.7, bright - dark * (1 - velocity)))
        if spread:
            side = np.clip((midi - 66) / 24, -1, 1) * spread
            y = y * np.array([1 - max(side, 0), 1 + min(side, 0)])
        s.ring_lay(out, y, count(t + rng.normal(0, loose / 2)), velocity ** power * rng.uniform(0.94, 1.04))
    return out


# ---- the concertina: a button accordion whose reeds stand in octaves, played like its little sister

class Concertina:
    def __init__(self):
        # its low reed sounds an octave under the name of the file
        self.reeds = Sampler('accordion/*.flac', octaves=-1)
        self.keys = [s.read(p, 1) for p in s.files('accordion/rel/*.flac')]


def squeeze(it, notes, n, seed, attack=0.045, release=0.085, soft=0.5, air=0.5, keys=0.5, swell=0.25, loose=0.008, sharp=0.0, early=0.45):
    """Notes that follow each other at once share one breath of the bellows. The harder it is pressed, the brighter the reeds and a hair the
    flatter; `soft` is how dark it is when it is played gently, `swell` how much each note grows into its middle, `air` and `keys` how much
    is heard of the bellows and the buttons, `sharp` a little push at the beginning of each note, for dancing. It begins before the beat by the
    share `early` of its attack, so that it is heard on it."""
    rng = np.random.default_rng(seed)
    out, breath = np.zeros((n, 2)), np.zeros(n)
    notes = sorted(notes)
    for j, (t, length, midi, velocity, *_) in enumerate(notes):
        size = count(length + release)
        c = np.arange(size) / SR
        u = np.clip(c / max(length, 0.05), 0, 1)
        force = velocity * (1 - swell * (1 - np.sin(np.pi * (0.18 + 0.70 * u)) ** 1.0))
        force = force * (1 + sharp * np.exp(-c / 0.06))
        x, base = it.reeds.get(midi)
        # pressed harder the reed gives way a little; at its beginning it has not come up to its note yet
        bend = -0.05 * (force - 0.5) - 0.12 * np.exp(-c / 0.020) + 0.012 * np.sin(TAU * rng.uniform(0.3, 0.7) * c + rng.uniform(0, 6))
        ratio = 2 ** ((midi - base + bend) / 12)
        y = s.respeed(longer(x, size * float(ratio.max()) + 64), ratio, size)
        dark = eq(y, ('low', 1150, 0.6), ('low', 2600, 0.6))
        much = np.clip(1 - soft * (1.25 - force) / 0.75, 0.05, 1)[:, None]
        y = (dark * (1 - much) + y * much) * (force ** 1.25)[:, None]
        y = s.fade(y, min(attack, 0.4 * length), min(release, 0.6 * size / SR))
        at = count(t - early * attack + rng.normal(0, loose / 2))
        s.ring_lay(out, y, at)
        if air:
            noise = s.sweep(rng.normal(size=size), 1500 + 700 * force, 0.7)
            s.ring_lay(breath, s.fade(noise / (np.std(noise) + 1e-9) * force ** 2, 0.03, 0.05), at, 0.00045 * air)
        if keys:
            click = it.keys[int(rng.integers(len(it.keys)))]
            k = int(np.argmax(np.abs(eq(click, ('high', 1200)))[count(0.08):])) + count(0.08) - 60
            click = eq(click[max(0, k):k + count(0.06)], ('high', 350), ('low', 5000))
            s.ring_lay(breath, s.fade(click, 0.001, 0.03), at + count(length), 0.010 * keys * rng.uniform(0.5, 1.0))
    # a small wooden box with leather in it
    out = s.ring_eq(out, ('high', 130), ('peak', 420, 0.9, 1.5), ('peak', 1150, 1.1, 2.0), ('peak', 2700, 1.2, -2.5), ('highshelf', 4200, 0.7, -5), ('low', 8000))
    return out + breath[:, None]


# ---- held notes: strings and a horn

class Section:
    """A section of strings or a horn: soft and loud recordings of the same notes, of which more of the loud is heard the louder it
    plays."""

    def __init__(self, pattern, soft='_v1', loud='_v[234]'):
        self.soft = Sampler(pattern, soft, 1)
        self.loud = Sampler(pattern, loud, 1)
        if not self.loud.rows:
            self.loud = self.soft


def sing(section, notes, n, seed, attack=0.14, release=0.30, early=0.06, swell=0.25, loose=0.02, dark=0.0):
    """Holds notes, each growing into its middle by `swell` and giving way to the next one. Notes that follow each other at once
    overlap, as with one bow."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        size = count(length + release)
        c = np.arange(size) / SR
        u = np.clip(c / max(length, 0.1), 0, 1)
        shape = 1 - swell * (1 - np.sin(np.pi * np.clip(0.15 + 0.75 * u, 0, 1)))
        force = np.clip(velocity * shape, 0, 1)
        more = np.clip((force - 0.35) / 0.5, 0, 1)
        y = np.zeros((size, 2))
        for part, gain in ((section.soft, np.cos(more * np.pi / 2)), (section.loud, np.sin(more * np.pi / 2))):
            if gain.max() < 0.02:
                continue
            x, base = part.get(midi)
            ratio = 2 ** ((midi - base) / 12)
            y += s.respeed(longer(x, size * ratio + 64), ratio, size) * gain[:, None]
        y *= (force ** 1.3)[:, None]
        if dark:
            y = eq(y, ('highshelf', 2000, 0.7, -dark * (1 - velocity)))
        y = s.fade(y, min(attack, 0.5 * length), min(release, 0.6 * size / SR))
        s.ring_lay(out, y, count(t - early + rng.normal(0, loose / 2)), rng.uniform(0.95, 1.05))
    return out


def trembled(sampler, notes, n, seed, attack=0.10, release=0.18):
    """Strings with the bow shaking: recordings of that, held for as long as the note is, and growing where velocity is given as (from, to)."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes, key=lambda q: q[0]):
        first, last = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        size = count(length + release)
        x, base = sampler.get(midi)
        ratio = 2 ** ((midi - base) / 12)
        y = s.respeed(longer(x, size * ratio + 64), ratio, size)
        loud = np.interp(np.arange(size) / SR, (0, length), (first, last)) ** 1.4
        s.ring_lay(out, s.fade(y * loud[:, None], min(attack, 0.4 * length), release), count(t - 0.03 + rng.normal(0, 0.004)))
    return out


# ---- glasses, stroked with a wet finger

def stroke(glasses, notes, n, seed, attack=0.55, release=1.1):
    """A glass harmonica from four wine glasses. A glass takes its time to speak and goes on after the finger has left it; as the finger goes
    round, it comes and goes a little."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        size = count(length + release)
        c = np.arange(size) / SR
        x, base = glasses.get(midi)
        x = x[count(1.2):]
        ratio = 2 ** ((midi - base) / 12)
        y = s.respeed(longer(x, size * ratio + 64), ratio, size)
        rate = rng.uniform(1.0, 1.5)
        y = y * (1 + 0.14 * np.sin(TAU * rate * c + rng.uniform(0, 6)))[:, None]
        # the higher tones of a glass are the finger: far away they are not heard
        y = eq(y, ('high', 0.55 * float(s.midi_hz(midi))), ('low', 2600 + 600 * velocity, 0.7))
        s.ring_lay(out, s.fade(y, min(attack, 0.6 * length), release), count(t - 0.10 + rng.normal(0, 0.01)), velocity ** 1.3)
    return out


# ---- drums

class Drum:
    """One drum by how hard it is hit: a list of (up to this velocity, files). `ratio` below 1 makes it larger."""

    def __init__(self, layers, ratio=1.0, longest=2.5, where=0.0, dies=None):
        self.layers = [(top, [p for pattern in files.split('|') for p in s.files(pattern)]) for top, files in layers]
        self.ratio, self.longest, self.where, self.dies, self.turn, self.ready = ratio, longest, where, dies, 0, {}

    def hit(self, rng, velocity):
        files = next((f for top, f in self.layers if velocity <= top), self.layers[-1][1])
        self.turn += 1
        path = files[self.turn % len(files)]
        if path not in self.ready:
            x = s.read(path, 2)
            x = x[s.onset(x, 0.08):][:count(self.longest * self.ratio)]
            self.ready[path] = x / (np.sqrt(np.mean(x[:count(0.08)] ** 2)) + 1e-9) * 0.2
        x = self.ready[path]
        ratio = self.ratio * rng.uniform(0.985, 1.015)
        y = s.respeed(x, ratio, int(len(x) / ratio))
        if self.dies:
            y = y * s.fall(np.maximum(np.arange(len(y)) / SR - 0.05, 0), self.dies)[:, None]
        y = s.fade(y, 0.0004, min(0.3, 0.3 * len(y) / SR)) * np.array([1 - max(self.where, 0), 1 + min(self.where, 0)])
        return y * velocity ** 1.6 * rng.uniform(0.93, 1.05)


def drum(it, hits, n, seed, loose=0.006):
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, velocity in sorted(hits):
        s.ring_lay(out, it.hit(rng, velocity), count(t + rng.normal(0, loose / 2)))
    return out


# ---- everybody, once read

class Band:
    """Who plays; each comes when first asked for."""
    MADE = {
        'concertina': Concertina,
        'guitar': lambda: Sampler('spanish/samples/*.flac', r'^(?!A1\.)'),
        'harp': lambda: Sampler(VCSL + 'Chordophones/Composite Chordophones/Folk Harp/*_v2_*.wav', r'^(?!.*_D2_)', 1),
        'pizz': lambda: Sampler('doublebass/pizz/*.wav', r'_[pm][abcd]\.'),
        'bow': lambda: Section(VSCO + 'Strings/Solo Contrabass/SusVib/*.wav'),
        'glasses': lambda: Sampler(VCSL + 'Idiophones/Friction Idiophones/Wine Glasses/Sustains/*/*.wav', None, 1, True),
        'bells': lambda: Sampler(VCSL + 'Idiophones/Struck Idiophones/Glockenspiel/*.wav', r'_(C5|C6|G4|G5|G6)_', 1, True),
        'horn': lambda: Section(VSCO + 'Brass/F Horn/sus/*.wav'),
        'violins': lambda: Section(VSCO + 'Strings/Violin Section/susVib/*.wav'),
        'violas': lambda: Section(VSCO + 'Strings/Viola Section/susvib/*.wav'),
        'cellos': lambda: Section(VSCO + 'Strings/Cello Section/susvib/*.wav'),
        'violins_tremble': lambda: Sampler(VSCO + 'Strings/Violin Section/Trem/*.wav', None, 1, named=True),
        'cellos_tremble': lambda: Sampler(VSCO + 'Strings/Cello Section/trem/*.wav', None, 1, named=True),
        'cellos_short': lambda: Sampler(VSCO + 'Strings/Cello Section/spic/*.wav', None, 1),
        'violas_short': lambda: Sampler(VSCO + 'Strings/Viola Section/spic/*.wav', None, 1),
        'drum_low': lambda: Drum([(0.62, FRAME + 'HDrumL_Hit_v2_*'), (2.0, FRAME + 'HDrumL_Hit_v3_*')], 0.86, 1.6, 0.0, 1.3),
        'drum_edge': lambda: Drum([(0.40, FRAME + 'HDrumS_HitMuted_v2_*'), (2.0, FRAME + 'HDrumS_HitMuted_v3_*')], 1.05, 0.6, 0.0),
        'bass_short': lambda: Sampler(VSCO + 'Strings/Solo Contrabass/Spic/*.wav', None, 1),
    }

    def __init__(self):
        self.here = {}

    def __getattr__(self, name):
        if name not in self.MADE:
            raise AttributeError(name)
        if name not in self.here:
            self.here[name] = self.MADE[name]()
        return self.here[name]


def shot(seconds, play_it, player, notes, seed=5, **more):
    """A few notes that do not come round, as (second, note, length, velocity), by one of the functions above. Stereo, `seconds` long."""
    rows = [(t, length, s.note(name), loud) for t, name, length, loud in notes]
    return play_it(player, rows, count(seconds + 12), seed, **more)[:count(seconds)]


class Desk:
    """The mixing desk: a dry sum and what is sent into the room."""

    def __init__(self, n, room):
        self.n, self.room = n, room
        self.dry, self.wet = np.zeros((n, 2)), np.zeros((n, 2))
        self.parts = {}

    def put(self, name, x, loud, where=0.0, wet=0.25, *steps, arc=None, wide=None):
        """Adds a part at a loudness (LUFS), so that the numbers of the mix mean something. `arc` is its level over the loop, as (share, dB)
        points, `wide` how much of its own width it keeps."""
        x = np.stack([x, x], 1) if x.ndim == 1 else x
        if steps:
            x = s.ring_eq(x, *steps)
        x = x * db(loud - s.loudness(x))
        if arc:
            x = x * db(np.interp(np.arange(self.n) / self.n, *np.array(arc, float).T))[:, None]
        if wide is not None:
            x = s.width(x, wide)
        if where:
            # what is moved to one side is folded over, not lost
            m = x.mean(1, keepdims=True)
            a = abs(where)
            x = ((1 - a) * x + a * m) * np.array([1 - max(where, 0), 1 + min(where, 0)]) * (1 + 0.35 * a)
        self.parts[name] = x
        self.dry += x
        self.wet += x * wet

    def finish(self, loud, *tone, press=(-20, 2.0), top=-3.0, width=0.85):
        """The room, a hand on the loud moments, the loudness."""
        x = self.dry + s.ring_convolve(s.ring_eq(self.wet, ('high', 180)), s.room(**self.room))
        x = s.ring_eq(x, ('high', 32), *tone)
        x = s.width(x, width)
        x = x * db(-20 - s.loudness(x))
        x = ring(lambda y: s.press(y, press[0], press[1], 0.015, 0.25), x)
        for _ in range(3):
            x = x * db(loud - s.loudness(x))
            x = ring(lambda y: y * s.ceiling(y, db(top))[:, None], x)
        return x
