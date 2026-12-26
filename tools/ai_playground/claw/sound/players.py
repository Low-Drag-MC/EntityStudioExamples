"""The band of the arcade: each player turns a list of notes into sound, from recordings of single notes or, for the string machine and
the soft lead, from their tones.

Notes are (seconds, length, midi, velocity). Everything is laid into a ring of n samples: what rings past the end of a loop is heard at
its beginning. For what does not loop, `shot` gives a ring so long that nothing comes round. Everything random comes from a seed.
"""
import os
import re

import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq


class Sampler:
    """Recordings named after their notes; every one is tuned, levelled and begun at its attack. Some libraries call the C of 262 Hz C3:
    for them `octaves` is 1. `want` picks files by name. `bars` are those of a vibraphone, whose tones are no whole multiples of each
    other."""

    def __init__(self, pattern, want=None, octaves=0, bars=False):
        self.rows, self.bars = {}, bars
        for path in s.files(pattern):
            name = os.path.basename(path)
            found = re.search(r'(?:^|_)([A-Ga-g][#b]?)(-?\d)(?:_|\.)', name)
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
            body = m[:count(0.35)] if len(m) < count(3) else m[count(0.05):count(0.8)]
            self.ready[path] = s.fade(x / (np.sqrt(np.mean(body ** 2)) + 1e-9) * 0.1, 0.0006), tuned(m, near, self.bars)
        return self.ready[path]


def tuned(m, near, bars=False):
    """The real pitch of a recording, looked for within 0.7 of a semitone of its name: from its period, where that is clear, or else from
    its spectrum."""
    hz = s.midi_hz(near)
    if not bars:
        _, midi, unsure = s.pitch(np.pad(m[count(0.04):count(0.6)], (0, 4000)), hz * 0.8, hz * 1.25, 0.01, max(800, int(4 * SR / hz)))
        sure = midi[(unsure < 0.1) & (np.abs(midi - near) < 0.75)][:25]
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


def layers(pattern, *bounds, octaves=0, bars=False):
    """An instrument recorded soft and loud: [(up to this velocity, its recordings)]."""
    return [(top, Sampler(pattern, want, octaves, bars)) for top, want in bounds]


def play(instrument, notes, n, seed, attack=0.0, release=0.12, dies=None, loose=0.008, dark=0.0, power=1.4):
    """Struck and plucked notes. `dark` takes highs (dB above 1.8 kHz) from soft ones, `dies` damps them all."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        sampler = next((it for top, it in instrument if velocity <= top), instrument[-1][1])
        x, base = sampler.get(midi)
        size = min(count(length + release), int(len(x) * 2 ** ((base - midi) / 12)) - 64)
        y = s.respeed(x, 2 ** ((midi - base) / 12), size)
        y = s.fade(y, max(attack, 0.0008), min(release, 0.8 * size / SR))
        if dies:
            y = y * s.fall(np.arange(size) / SR, dies)[:, None]
        if dark:
            y = eq(y, ('highshelf', 1800, 0.7, -dark * (1 - velocity)))
        s.ring_lay(out, y, count(t + rng.normal(0, loose / 2)), velocity ** power * rng.uniform(0.94, 1.04))
    return out


# ---- what is done to a whole part, going round with the loop

def tremolo(x, turns, depth=0.2, across=1.0, phase=0.0):
    """Swells `turns` times in the loop, left and right against each other by `across`."""
    a = TAU * turns * np.arange(len(x)) / len(x) + phase
    return x * np.stack([1 - depth * (0.5 + 0.5 * np.sin(a)), 1 - depth * (0.5 + 0.5 * np.sin(a + np.pi * across))], 1)


def chorus(x, turns, depth=0.0022, late=0.011, mix=0.5):
    """A second player a little behind whose pitch sways: what made every keyboard of those years wide."""
    n = len(x)
    pad = count(late + 2 * depth) + 64
    out = np.empty_like(x)
    for side in range(2):
        y = np.concatenate([x[-pad:, side], x[:, side]])
        sway = late + depth * np.sin(TAU * turns * np.arange(n) / n + side * np.pi / 2)
        out[:, side] = s.warp(y, pad + np.arange(n) - sway * SR)
    return x * (1 - 0.5 * mix) + out * mix


# ---- bass

class Bass:
    """A bass whose strings were recorded note by note; a string that is plucked begins sharp and slides down to its note, and most of that
    is taken out again. The library names its notes an octave too high."""

    def __init__(self):
        self.notes, self.used, self.ready = {}, {}, {}
        for path in s.files('bass/sustain/*.wav'):
            name, layer, turn = re.match(r'([a-g]b?\d)_(\w+)_rr(\d)', os.path.basename(path)).groups()
            self.notes.setdefault(layer, {}).setdefault(s.note(name) - 12, []).append(path)

    def get(self, midi, layer):
        near = min(self.notes[layer], key=lambda m: (abs(m - midi + 0.1), m))
        k = self.used[layer, near] = self.used.get((layer, near), -1) + 1
        path = sorted(self.notes[layer][near])[k % len(self.notes[layer][near])]
        if path not in self.ready:
            x = s.read(path, 1)
            x = x[s.onset(x, 0.2):]
            off, slide, time = self.slides(x, near)
            self.ready[path] = s.fade(x, 0.0008), near + off + 0.9 * slide * np.exp(-np.arange(len(x)) / SR / time)
        return self.ready[path]

    @staticmethod
    def slides(x, near):
        """How far a recording is from its name, how much further at its start, and how fast that goes away."""
        hz = s.midi_hz(near)
        t, m, unsure = s.pitch(x[:count(1.6)], hz * 0.7, hz * 1.5, 0.02, 4096)
        good = (unsure < 0.35) & (np.abs(m - near) < 1.2)
        t, m = t[good], m[good] - near
        if len(m) < 7:
            return 0.0, 0.0, 1.0
        best = None
        for time in (0.08, 0.15, 0.3, 0.6, 1.2):
            curve = np.stack([np.ones(len(t)), np.exp(-t / time)], 1)
            fit, *_ = np.linalg.lstsq(curve, m, rcond=None)
            miss = float(np.mean(np.abs(curve @ fit - m)))
            if best is None or miss < best[0]:
                best = miss, float(fit[0]), float(fit[1]), time
        return best[1:]


def bass(strings, notes, n, seed, thumb=1100, body=0.5):
    """Round: fingers near the neck, the highs left in the wood. One string, so that each note ends the one before. Mono."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    notes = sorted(notes)
    for k, (t, length, midi, velocity, *_) in enumerate(notes):
        after = notes[(k + 1) % len(notes)][0] + (n / SR if k + 1 == len(notes) else 0) - t
        length = min(length, after)
        size = count(length + 0.045)
        x, base = strings.get(midi, 'pp' if velocity < 0.45 else 'p' if velocity < 0.8 else 'f')
        base = np.pad(base, (0, max(0, size - len(base))), 'edge')[:size]
        y = s.respeed(x, 2 ** ((midi - base) / 12), size)
        y /= np.sqrt(np.mean(y[count(0.02):count(0.16)] ** 2)) * 4 + 1e-9
        y = s.fade(y, 0.0010, 0.045)
        # softer notes are rounder
        y = eq(y, ('low', thumb * (0.55 + 0.6 * velocity), 0.7))
        s.ring_lay(out, y, count(t + rng.normal(0, 0.002)), (0.45 + 0.55 * velocity) * rng.uniform(0.96, 1.03))
    out = ring(lambda y: s.press(y, -20, 3.5, 0.008, 0.12), out / (np.abs(out).max() + 1e-9))
    # the lowest notes are heard on small loudspeakers by their overtones
    warm = s.bend(np.concatenate([out[-2000:], out, out[:2000]]), 2.2, 0.35)[2000:-2000]
    return out + body * s.ring_eq(warm, ('high', 110), ('low', 900))


# ---- guitar

class Guitar(Sampler):
    """An electric guitar straight from its pickup."""

    def __init__(self, soft=True):
        super().__init__('guitar/samples/bridge/*.wav', '_soft_' if soft else r'_s\d_\d')


def guitar(it, notes, n, seed):
    """Clean, close to the bridge, each note short or held; the pickup goes through a small amplifier. Mono."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    for t, length, midi, velocity, *_ in sorted(notes):
        x, base = it.get(midi)
        size = count(length + 0.03)
        y = s.respeed(x[:, 0], 2 ** ((midi - base) / 12), size)
        y = s.fade(y, 0.0006, min(0.03, 0.4 * length))
        if length < 0.10:
            y = eq(y, ('high', 350))
        s.ring_lay(out, y, count(t + rng.normal(0, 0.0025)), velocity ** 1.2 * rng.uniform(0.92, 1.05))
    out = s.ring_eq(out / (np.abs(out).max() + 1e-9), ('high', 160), ('peak', 480, 0.8, -3), ('peak', 2300, 0.8, 3), ('low', 6500, 0.7))
    out = ring(lambda y: s.press(y, -26, 3, 0.004, 0.09, makeup=6), out)
    return s.ring_eq(ring(lambda y: s.bend(y, 1.3, 0.1), out), ('low', 5200, 0.7), ('low', 7000))


# ---- worked out from their tones

def strings(notes, n, seed, bright=1900, attack=0.20, release=0.45, swell=0.0):
    """A string machine: for each note three saw waves that are not quite in tune, their highs kept back."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        size = count(length + release)
        c = np.arange(size) / SR
        hz = float(s.midi_hz(midi))
        y = np.zeros((size, 2))
        for voice, (cents, where) in enumerate(((-6, -0.8), (0.5, 0.0), (7, 0.8))):
            turn = TAU * hz * 2 ** (cents / 1200) * c + rng.uniform(0, TAU)
            wave = np.zeros(size)
            for k in range(1, int(min(40, 5200 / hz)) + 1):
                wave += np.sin(k * turn + 0.3 * k) / k / np.sqrt(1 + (k * hz / bright) ** 4)
            y += s.pan(wave, where)
        shape = ease(c / attack) * ease((length + release - c) / release) * (1 + swell * np.clip(c / length, 0, 1))
        s.ring_lay(out, y * shape[:, None], count(t), velocity * 0.1)
    return chorus(out, max(1, round(n / SR * 0.6)), 0.0025, 0.012, 0.5)


def lead(notes, n, seed, vibrato=0.16, bright=1500, attack=0.028, release=0.16):
    """A soft lead: hardly more than its first three tones, with a vibrato that comes late, a little breath, and a slide up into some notes."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    notes = sorted(notes)
    for j, (t, length, midi, velocity, *_) in enumerate(notes):
        size = count(length + release)
        c = np.arange(size) / SR
        # from the note before, if that has just ended
        before = notes[j - 1] if j else None
        close = before is not None and t - before[0] - before[1] < 0.06 and abs(before[2] - midi) < 6
        slide = (before[2] - midi) * 0.7 * np.exp(-c / 0.022) if close else -0.5 * np.exp(-c / 0.03)
        turn = TAU * np.cumsum(s.midi_hz(midi + slide + vibrato * ease((c - 0.22) / 0.35) * np.sin(TAU * 5.3 * c + rng.uniform(0, 1)))) / SR
        hz = float(s.midi_hz(midi))
        y = sum(gain * np.sin(k * turn) / np.sqrt(1 + (k * hz / bright) ** 2) for k, gain in ((1, 1.0), (2, 0.34), (3, 0.30), (4, 0.10), (5, 0.09), (7, 0.04)))
        air = s.sweep(rng.normal(size=size), 2.0 * hz, 3.0)
        y = y + 0.10 * air / (np.std(air) + 1e-9)
        s.ring_lay(out, y * ease(c / attack) * ease((length + release - c) / release) * (1 - 0.15 * np.clip(c / 0.5, 0, 1)), count(t), velocity * 0.2)
    return np.stack([out, out], 1)


# ---- drums

class Drum:
    """One drum of a small old jazz kit: for each microphone its recordings by how hard it was hit. `mics` is a list of (files, gain, pan or
    None for stereo). `ratio` below 1 makes it larger."""

    def __init__(self, mics, power=1.0, longest=None, choke=None, dies=None, ratio=1.0, steps=()):
        self.power, self.longest, self.choke, self.dies, self.ratio, self.steps = power, longest, choke, dies, ratio, steps
        self.mics = []
        for pattern, gain, where in mics:
            rows = {}
            for path in s.files(pattern):
                hard = int((re.search(r'_vl?(\d+)[_.]', path) or [0, 1])[1])
                turn = int((re.search(r'_rr(\d+)', path) or [0, 0])[1])
                rows.setdefault(hard, {})[turn] = path
            self.mics.append((rows, gain, where))
        self.hards = sorted(self.mics[0][0])
        self.turn = 0

    def hit(self, rng, velocity):
        """The stereo sound of one hit; the velocity (0 to 1) chooses the recording, and all are made equally loud."""
        at = np.clip(velocity ** self.power, 0, 1) * (len(self.hards) - 1)
        hard = self.hards[int(np.clip(round(at + rng.uniform(-0.45, 0.45)), 0, len(self.hards) - 1))]
        self.turn += 1
        out, begin = None, None
        for rows, gain, where in self.mics:
            row = rows[min(rows, key=lambda k: abs(k - hard))]
            turns = sorted(row)
            x = s.read(row[turns[self.turn % len(turns)]])
            begin = s.onset(x) if begin is None else begin
            x = x[begin:]
            if self.longest:
                x = x[:count(self.longest * self.ratio)]
            x = gain * (x if where is None and x.shape[1] == 2 else s.pan(x.mean(1), where or 0))
            if out is None:
                out = x.copy()
            else:
                out = s.lay(np.concatenate([out, np.zeros((max(0, len(x) - len(out)), 2))]), x, 0)
        first = np.mean(out[:count(0.06)] ** 2, 0).sum()
        out *= 0.1 / (np.sqrt(first) + 1e-9)
        ratio = self.ratio * rng.uniform(0.988, 1.012)
        out = s.respeed(out, ratio, int(len(out) / ratio) - 8)
        if self.steps:
            out = eq(out, *self.steps)
        if self.dies:
            # a blanket in the drum: after its blow it is gone within this time
            out *= s.fall(np.maximum(np.arange(len(out)) / SR - 0.05, 0), self.dies)[:, None]
        return s.fade(out, 0.0004, min(0.05, 0.2 * len(out) / SR)) * rng.uniform(0.94, 1.04)


def kit():
    """The kit, soft: a felt in the bass drum, a wallet on the snare."""
    k = 'jazz/Samples/'

    def drum(piece, kind, close, own, above=1.0, room=0.5, **more):
        return Drum([(f'{k}{own}/{piece}/{own}_{piece}_{kind}_vl*.flac', close, 0.0), (f'{k}oh/{piece}/oh_{piece}_{kind}_vl*.flac', above, None),
                     (f'{k}room/{piece}/room_{piece}_{kind}_vl*.flac', room, None)], **more)

    def shaken(pattern, where, **more):
        return Drum([(f'{k}perc/close/{pattern}', 1.0, where), (f'{k}perc/oh/{pattern.replace("_Close", "_Overhead")}', 0.5, None)], **more)

    return {'kick': drum('kick', 'snoff', 1.2, 'kickmic', 0.4, 0.25, dies=0.34, ratio=0.92),
            'snare': drum('snare', 'center', 1.0, 'snaremic', 0.8, 0.5, dies=0.40, ratio=0.93),
            'stick': drum('snare', 'crossstick', 1.0, 'snaremic', 0.8, 0.6, longest=0.5),
            'hat': drum('hh', 'closed', 0.4, 'snaremic', 1.0, 0.3, choke='hat', longest=0.5),
            'open': drum('hh', 'half', 0.4, 'snaremic', 1.0, 0.3, choke='hat', longest=0.9),
            'pedal': drum('hh', 'pedal', 0.5, 'snaremic', 1.0, 0.3, choke='hat', longest=0.5),
            'high': drum('htom', 'center', 1.0, 'snaremic', 0.8, 0.5, longest=1.0, dies=0.7),
            'low': drum('ltom', 'center', 1.0, 'kickmic', 0.8, 0.5, longest=1.2, dies=0.8),
            'crash': drum('crash', 'crash', 0.2, 'snaremic', 1.0, 0.6, longest=3.5),
            'ride': drum('ride', 'ride', 0.2, 'snaremic', 1.0, 0.4, longest=2.0),
            'shaker': shaken('shaker/LShaker_Shake1D_rr*_Close.wav', 0.5, longest=0.13),
            'shaken': shaken('shaker/LShaker_Shake1U_rr*_Close.wav', 0.5, longest=0.12),
            'tambourine': shaken('tambourine/Tamb1_Shake_rr*_Close.wav', -0.5, longest=0.20)}


def drum(pieces, hits, n, seed, loose=0.004):
    """Plays (seconds, piece, velocity) into the ring; gives each piece apart."""
    rng = np.random.default_rng(seed)
    out = {}
    hits = sorted(hits)
    for k, (t, piece, velocity) in enumerate(hits):
        it = pieces[piece]
        x = it.hit(rng, velocity) * velocity ** 1.35
        if it.choke:
            # the next touch of the same cymbal ends this one
            after = next((u + turn for turn in (0, n / SR) for u, p, _ in hits if pieces[p].choke == it.choke and u + turn > t + 0.001), None)
            if after is not None and count(after - t) < len(x):
                x = s.fade(x[:count(after - t) + count(0.012)], 0, 0.014)
        s.ring_lay(out.setdefault(piece, np.zeros((n, 2))), x, count(t + rng.normal(0, loose / 2)))
    return out


# ---- everybody, once read

class Band:
    def __init__(self):
        k = 'vcsl/Electrophones/TX81Z/FM Piano/*.wav'
        self.keys = layers(k, (0.45, '_vl1'), (0.80, '_vl2'), (1.0, '_vl3'))
        self.vibes = layers('vcsl/Idiophones/Struck Idiophones/Vibraphone/Soft Mallets/*.wav', (0.55, '_v1_'), (1.0, '_v2_'), octaves=1, bars=True)
        self._bass = self._guitar = self._kit = None

    @property
    def bass(self):
        self._bass = self._bass or Bass()
        return self._bass

    @property
    def guitar(self):
        self._guitar = self._guitar or Guitar()
        return self._guitar

    @property
    def kit(self):
        self._kit = self._kit or kit()
        return self._kit


class Desk:
    """The mixing desk: a dry sum and what is sent into the room."""

    def __init__(self, n, room):
        self.n, self.room = n, room
        self.dry, self.wet = np.zeros((n, 2)), np.zeros((n, 2))
        self.parts = {}

    def put(self, name, x, loud, where=0.0, wet=0.25, *steps, arc=None):
        """Adds a part at a loudness (LUFS), so that the numbers of the mix mean something. `arc` is its level over the loop, as (share, dB)
        points."""
        x = np.stack([x, x], 1) if x.ndim == 1 else x
        if steps:
            x = s.ring_eq(x, *steps)
        x = x * db(loud - s.loudness(x))
        if arc:
            x = x * db(np.interp(np.arange(self.n) / self.n, *np.array(arc, float).T))[:, None]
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
        x = self.dry + s.ring_convolve(s.ring_eq(self.wet, ('high', 200)), s.room(**self.room))
        x = s.ring_eq(x, ('high', 32), *tone)
        x = s.width(x, width)
        x = x * db(-20 - s.loudness(x))
        x = ring(lambda y: s.press(y, press[0], press[1], 0.015, 0.20), x)
        for _ in range(3):
            x = x * db(loud - s.loudness(x))
            x = ring(lambda y: y * s.ceiling(y, db(top))[:, None], x)
        return x
