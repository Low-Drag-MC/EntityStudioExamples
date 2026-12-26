"""The players of the music: each turns a list of notes into sound, from recordings.

Notes are (seconds, length, midi, velocity, style). Everything is laid into a ring, so what rings past the end of the loop is
heard at its beginning. Everything random comes from a seed.
"""
import os
import re

import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq

# ---- notes that were recorded one by one


class Sampler:
    """Recordings named after their notes; every one is tuned, levelled and begun at its attack. `octaves` corrects how a library
    counts them."""

    def __init__(self, pattern, octaves=0, layer=None, want=None):
        self.rows = {}
        for path in s.files(pattern):
            name = os.path.basename(path)
            found = re.search(r'(?:^|_)([A-Ga-g][#b]?)(-?\d)(?:_|\.)', name)
            if not found or (layer and not re.search(layer, name)) or (want and not want(name)):
                continue
            self.rows.setdefault(s.note(found.group(1) + found.group(2)) + 12 * octaves, []).append(path)
        self.used, self.ready = {}, {}

    def get(self, midi, spread=0.0):
        near = min(self.rows, key=lambda m: (abs(m - midi - 0.1), m))
        k = self.used[near] = self.used.get(near, -1) + 1
        path = self.rows[near][k % len(self.rows[near])]
        if path not in self.ready:
            x = s.read(path, 2)
            x = x[s.onset(x, 0.12):]
            m = x.mean(1)
            self.ready[path] = s.fade(x / (np.sqrt(np.mean(m[:count(0.35)] ** 2)) + 1e-9) * 0.1, 0.0006), tuned(m, near)
        return self.ready[path]


def tuned(m, near):
    """The real pitch of a recording, looked for within 0.7 of a semitone of its name."""
    m = m[count(0.05):count(1.05)]
    if len(m) < count(0.15):
        m = np.pad(m, (0, count(0.15) - len(m)))
    size = 1 << 17
    a = np.abs(np.fft.rfft(m * np.hanning(len(m)), size))
    hz = np.fft.rfftfreq(size, 1 / SR)
    off = np.linspace(-0.7, 0.7, 141)
    score = np.zeros(len(off))
    for part in range(1, 7):
        f = part * s.midi_hz(near + off)
        if f[-1] < 9000:
            band = (hz > f[0] * 0.98) & (hz < f[-1] * 1.02)
            score += np.interp(f, hz, a) / (a[band].max() + 1e-12) * np.sqrt(a[band].max())
    return near + float(off[np.argmax(score)])


def play(sampler, notes, n, seed, early=0.0, attack=0.0, release=0.12, dies=None, loose=0.004, wide=0.0, dark=0.0):
    """Lays the notes into a ring of n samples. `early` is how long the instrument needs to speak, `wide` spreads the notes by
    pitch from side to side, `dark` takes the highs from soft notes."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        x, base = sampler.get(midi)
        size = min(count(length + release), int(len(x) * 2 ** ((base - midi) / 12)) + 64)
        y = s.respeed(x, 2 ** ((midi - base) / 12), size)
        y = s.fade(y, max(attack, 0.0008), min(release, 0.8 * size / SR))
        if dies:
            y = y * s.fall(np.arange(size) / SR, dies)[:, None]
        if dark:
            y = eq(y, ('highshelf', 2500, 0.7, -dark * (1 - velocity)))
        if wide:
            side = np.clip((midi - 72) / 16, -1, 1) * wide
            y = y * np.array([1 - max(side, 0), 1 + min(side, 0)])
        s.ring_lay(out, y, count(t - early + rng.normal(0, loose / 2)), velocity ** 1.5 * rng.uniform(0.94, 1.06))
    return out


# ---- the zither

def zither():
    where = 'vcsl/Chordophones/Zithers/Dan Tranh/'
    return {'n': Sampler(where + 'Normal/*.wav', 1), 'v': Sampler(where + 'Vibrato/*.wav', 1),
            't': Sampler(where + 'Tremolo/*.wav', 1)}


def pluck(strings, notes, n, seed, loose=0.003, damp=None, bright=0.0):
    """Plays the zither. Styles: n plain, v with vibrato, u pushed up into the note from below, d let down behind the note,
    m damped with the hand, t tremolo, g grace note before."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    notes = sorted(notes)
    for t, length, midi, velocity, style in notes:
        kind = {'v': 'v', 't': 't'}.get(style, 'n')
        x, base = strings[kind].get(midi)
        ring = 0.35 if style != 'm' else 0.05
        size = count(length + ring)
        c = np.arange(size) / SR
        bend = np.zeros(size)
        if style == 'u':
            bend = -2.0 * (1 - ease((c - 0.045) / 0.075))
        elif style == 'd':
            bend = -2.0 * ease((c - 0.6 * length) / 0.12)
        elif style == 'g':
            s.ring_lay(out, short(strings['n'], midi + 2, 0.055), count(t - 0.052), 0.6 * velocity ** 1.4)
        elif style == 'n' and length > 0.4:
            bend = 0.10 * ease((c - 0.18) / 0.2) * np.sin(TAU * 5.4 * c + rng.uniform(0, 6))
        ratio = 2 ** ((midi - base + bend) / 12)
        size = min(size, int(len(x) / ratio.max()) - 8) if size * ratio.max() > len(x) else size
        y = s.respeed(x, ratio[:size], size)
        if style == 'm':
            y = y * s.fall(c[:size], 0.16)[:, None]
        elif damp:
            y = y * s.fall(np.maximum(c[:size] - length, 0), damp)[:, None]
        # a soft pluck is a dark pluck
        y = eq(y, ('highshelf', 2600, 0.7, bright - 9 * (1 - velocity)))
        side = np.clip((midi - 74) / 22, -0.5, 0.5)
        y = s.fade(y, 0.0006, min(0.12, 0.5 * size / SR)) * np.array([1 - max(side, 0), 1 + min(side, 0)])
        s.ring_lay(out, y, count(t + rng.normal(0, loose)), velocity ** 1.4)
    return out


def short(sampler, midi, seconds):
    x, base = sampler.get(midi)
    y = s.respeed(x, 2 ** ((midi - base) / 12), count(seconds))
    return s.fade(y, 0.0006, 0.02)


def sweep_up(strings, n, at, low, high, seconds, scale, seed, loud=0.5):
    """A finger drawn over the strings: every note of the scale from low to high (or down), faster and faster, into `at`."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    midis = [m for m in range(min(low, high), max(low, high) + 1) if m % 12 in scale]
    if high < low:
        midis.reverse()
    for k, midi in enumerate(midis):
        u = k / max(1, len(midis) - 1)
        x, base = strings['n'].get(midi)
        size = count(0.7)
        y = s.respeed(x, 2 ** ((midi - base) / 12), size) * s.fall(np.arange(size) / SR, 0.6)[:, None]
        t = at - seconds * (1 - u ** 0.85) + rng.normal(0, 0.003)
        s.ring_lay(out, s.pan(s.fade(y, 0.0006, 0.1).mean(1), 1.2 * u - 0.6), count(t), loud * (0.35 + 0.65 * u) * rng.uniform(0.8, 1.1))
    return out


# ---- the basses

def bass_strings():
    rows = {}
    for folder, kinds in (('sustain', ('pp', 'p', 'f', 'ff')), ('staccato', ('staccato',))):
        for path in s.files(f'bass/{folder}/*.wav'):
            name, kind, turn = re.match(r'([a-g]b?\d)_(\w+)_rr(\d)', os.path.basename(path)).groups()
            rows.setdefault(kind, {}).setdefault(s.note(name) - 12, []).append(path)
    return {kind: Rows(r) for kind, r in rows.items()}


class Rows(Sampler):
    def __init__(self, rows):
        self.rows, self.used, self.ready = rows, {}, {}


def bass(strings, notes, n, seed):
    """An electric bass through one line: style f finger, s hit hard, x dead, g slid up into. Mono, in a ring."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    notes = sorted(notes)
    for k, (t, length, midi, velocity, style) in enumerate(notes):
        after = (notes[k + 1][0] if k + 1 < len(notes) else notes[0][0] + n / SR) - t
        length = min(length, after)
        size = count(length) + count(0.04)
        x, base = strings[{'f': 'f' if velocity > 0.6 else 'p', 'g': 'f'}.get(style, 'ff')].get(midi)
        c = np.arange(size) / SR
        bend = -3.0 * (1 - ease(c / 0.09)) if style == 'g' else 0
        y = s.respeed(x.mean(1), 2 ** ((midi - base + bend) / 12) * np.ones(size), size)
        y /= np.abs(y[:count(0.25)]).max() + 1e-9
        if style == 'x':
            y = eq(y, ('low', 900)) * s.fall(c, 0.08)
        s.ring_lay(out, s.fade(y, 0.0006, 0.03 if length > 0.12 else 0.015), count(t + rng.normal(0, 0.0015)), 0.3 + 0.7 * velocity)
    return out


def low_synth(notes, n, seed, open_=(180, 900), drive=1.6, square=0.35):
    """A synthetic bass: two saws and a square an octave below, a filter that shuts with every note."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    notes = sorted(notes)
    for t, length, midi, velocity, style in notes:
        size = count(length + 0.02)
        c = np.arange(size) / SR
        hz = s.midi_hz(midi)
        tone = np.zeros(size)
        for off, gain in ((0.9965, 0.5), (1.0035, 0.5)):
            tone += gain * saw(hz * off, size, rng.uniform())
        tone += square * np.sign(np.sin(TAU * hz / 2 * c)) * 0.5 + 0.5 * np.sin(TAU * hz * c)
        cut = open_[0] + (open_[1] * (0.4 + velocity)) * s.fall(c, 0.32)
        y = s.sweep(tone, cut, 1.6, 'low')
        y = s.bend(y, drive, 0.1, 2) * s.ease(c / 0.003) * np.minimum(1, 0.35 + 0.65 * s.fall(c, 0.5))
        s.ring_lay(out, s.fade(y, 0, 0.02), count(t), 0.3 + 0.7 * velocity)
    return out


def saw(hz, n, phase=0.0):
    """A saw tooth without what would fold back (polyBLEP)."""
    step = hz / SR
    p = (phase + step * np.arange(n)) % 1
    y = 2 * p - 1
    a = p < step
    y[a] -= 2 * (p[a] / step) - (p[a] / step) ** 2 - 1
    b = p > 1 - step
    u = (p[b] - 1) / step
    y[b] -= u ** 2 + 2 * u + 1
    return y


# ---- drums

class Drum:
    """One drum: for each microphone its recordings by how hard it was hit. `mics` is a list of (files, gain, pan or None
    for stereo)."""

    def __init__(self, mics, bus, power=1.0, longest=None, choke=None, dies=None, ratio=1.0):
        self.bus, self.power, self.longest, self.choke, self.dies, self.ratio = bus, power, longest, choke, dies, ratio
        self.mics = []
        for pattern, gain, where in mics:
            layers = {}
            for path in s.files(pattern):
                hard = int((re.search(r'_vl?(\d+)[_.]', path) or [0, 1])[1])
                layer = layers.setdefault(hard, {})
                turn = re.search(r'_rr(\d+)', path)
                layer[int(turn[1]) if turn else len(layer)] = path
            self.mics.append((layers, gain, where))
        self.hards = sorted(self.mics[0][0])
        self.turn = 0

    def hit(self, rng, velocity):
        at = np.clip(velocity ** self.power, 0, 1) * (len(self.hards) - 1)
        hard = self.hards[int(np.clip(round(at + rng.uniform(-0.45, 0.45)), 0, len(self.hards) - 1))]
        self.turn += 1
        out, begin = None, None
        for layers, gain, where in self.mics:
            layer = layers[min(layers, key=lambda k: abs(k - hard))]
            turns = sorted(layer)
            x = s.read(layer[turns[self.turn % len(turns)]])
            if begin is None or self.bus == 'small':
                begin = s.onset(x)
            x = x[begin:]
            if self.longest:
                x = x[:count(self.longest)]
            x = gain * (x if where is None and x.shape[1] == 2 else s.pan(x.mean(1), where or 0))
            if out is None:
                out = x.copy()
            else:
                out = s.lay(np.concatenate([out, np.zeros((max(0, len(x) - len(out)), 2))]), x, 0)
        if self.ratio != 1:
            out = s.respeed(out, self.ratio, int(len(out) / self.ratio))
        if self.dies:
            out = out * s.fall(np.maximum(np.arange(len(out)) / SR - 0.05, 0), self.dies)[:, None]
        return s.fade(out, 0, min(0.05, 0.2 * len(out) / SR)) * rng.uniform(0.94, 1.04)


def beat_kit():
    """A big old rock kit, heard close: made for a beat that struts."""
    k = 'rusty/Samples/'

    def drum(folder, close, above, where, bus, **more):
        return Drum([(f'{k}{folder}/cl/*.flac', close, where), (f'{k}{folder}/oh/*.flac', above, None)], bus, **more)

    return {
        'kick': Drum([(k + 'kick_24/kick/kick/*.flac', 1.0, 0), (k + 'kick_24/kick/oh/*.flac', 0.25, None)], 'kick', dies=0.40),
        'snare': Drum([(k + 'snare_14/center/top/*.flac', 1.1, 0.03), (k + 'snare_14/center/btm/*.flac', -0.28, 0.03),
                       (k + 'snare_14/center/oh/*.flac', 0.6, None)], 'snare', dies=0.9),
        'rim': Drum([(k + 'snare_14/rimshot/top/*.flac', 0.9, 0.03), (k + 'snare_14/rimshot/btm/*.flac', -0.25, 0.03),
                     (k + 'snare_14/rimshot/oh/*.flac', 0.6, None)], 'snare', dies=0.9),
        'hat': drum('hihat_14/tc', 0.8, 0.4, 0.35, 'hats', choke='hat', longest=0.5),
        'half': drum('hihat_14/ho', 0.6, 0.4, 0.35, 'hats', choke='hat', longest=1.2),
        'open': drum('hihat_14/open', 0.65, 0.4, 0.35, 'hats', choke='hat', longest=1.6),
        'tom1': drum('tom_14/center', 1.0, 0.5, 0.35, 'toms', longest=1.2),
        'tom2': drum('tom_15/center', 1.0, 0.5, 0.05, 'toms', longest=1.2),
        'tom3': drum('tom_18/center', 0.9, 0.5, -0.35, 'toms', longest=1.4),
        'crash': drum('crash_17/cr', 0.5, 0.9, -0.4, 'metal', longest=4.0),
        'china': drum('china_18/cn', 0.6, 1.1, 0.5, 'metal', longest=2.4),
    }


def drum(kit, hits, n, seed):
    """Plays (seconds, piece, velocity) into a ring and gives the kit's groups apart, each stereo."""
    rng = np.random.default_rng(seed)
    out = {}
    hits = sorted(hits)
    for k, (t, piece, velocity) in enumerate(hits):
        it = kit[piece]
        x = it.hit(rng, velocity)
        if it.choke:
            ring = hits[k + 1:] + [(u + n / SR, p, v) for u, p, v in hits[:8]]
            after = next((u for u, p, _ in ring if kit[p].choke == it.choke and u > t + 0.001), None)
            if after is not None and count(after - t) < len(x):
                x = s.fade(x[:count(after - t) + count(0.012)], 0, 0.014)
        s.ring_lay(out.setdefault(it.bus, np.zeros((n, 2))), x, count(t))
    return out


def glue(groups, levels, crush=0.35):
    """The drum groups on one bus: each at its level, treated, and under it a copy that is squeezed flat."""
    out = None
    for name, x in groups.items():
        if name == 'kick':
            x = s.ring_eq(x, ('high', 34), ('peak', 62, 1.1, 4), ('peak', 330, 0.8, -7), ('peak', 3400, 0.9, 6), ('low', 10000))
        elif name == 'snare':
            x = s.ring_eq(x, ('high', 110), ('peak', 200, 1.0, 3), ('peak', 480, 1.0, -4), ('peak', 4200, 0.8, 4))
        elif name == 'toms':
            x = s.ring_eq(x, ('high', 55), ('peak', 100, 0.9, 3), ('peak', 420, 0.8, -6), ('peak', 4500, 0.8, 4))
        elif name == 'hats':
            x = s.ring_eq(x, ('high', 600), ('highshelf', 7000, 0.7, 1.0))
        elif name == 'metal':
            x = s.ring_eq(x, ('high', 380), ('highshelf', 8000, 0.7, 1.0))
        x = x * db(levels.get(name, 0))
        out = x if out is None else out + x
    flat = ring(lambda y: s.press(eq(y, ('high', 60)), -30, 8, 0.004, 0.09), out)
    flat = s.bend(flat / (np.percentile(np.abs(flat), 99.9) + 1e-9), 1.2, 0, 2)
    return out + crush * flat * np.percentile(np.abs(out), 99.9)


def ring(what, x):
    """Something with a memory, like a compressor, over a ring: it has heard the end before it hears the beginning."""
    lead = count(3.0)
    return what(np.concatenate([x[-lead:], x]))[lead:]
