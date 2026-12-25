"""The players of the music: each turns a list of notes into sound, from recordings of single notes.

Notes are (seconds, length, midi, velocity, style). Everything is laid into a ring of n samples: what rings past the end of the loop is
heard at its beginning. Everything random comes from a seed.
"""
import os
import re

import numpy as np

import sound as s
from sound import SR, TAU, count, ease, eq

VSCO, PIPES = 'vsco/', 'vcsl/Aerophones/Edge-blown Aerophones/'


class Sampler:
    """Recordings named after their notes; every one is tuned, levelled and begun at its attack. The libraries call the C of 262 Hz
    C3, so that all of it is an octave up. `want` picks files by name."""

    def __init__(self, pattern, want=None, octaves=1):
        self.rows = {}
        for path in s.files(pattern):
            name = os.path.basename(path)
            found = re.search(r'(?:^|_)([A-Ga-g][#b]?)(-?\d)(?:_|\.)', name)
            if found and (want is None or want(name)):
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
            body = m[:count(0.35)] if len(m) < count(3) else m[count(0.2):count(1.6)]
            self.ready[path] = s.fade(x / (np.sqrt(np.mean(body ** 2)) + 1e-9) * 0.1, 0.0006), tuned(m, near)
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


def ring(what, x):
    """Something with a memory, like a compressor, over a ring: it has heard the end before it hears the beginning."""
    lead = count(3.0)
    return what(np.concatenate([x[-lead:], x]))[lead:]


# ---- short notes

def play(sampler, notes, n, seed, early=0.0, attack=0.0, release=0.12, dies=None, loose=0.008, dark=0.0):
    """Struck, plucked or bounced notes. `early` is how long the instrument needs to speak, `dark` takes the highs from soft ones."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        x, base = sampler.get(midi)
        size = min(count(length + release), int(len(x) * 2 ** ((base - midi) / 12)) - 64)
        y = s.respeed(x, 2 ** ((midi - base) / 12), size)
        y = s.fade(y, max(attack, 0.0008), min(release, 0.8 * size / SR))
        if dies:
            y = y * s.fall(np.arange(size) / SR, dies)[:, None]
        if dark:
            y = eq(y, ('highshelf', 2200, 0.7, -dark * (1 - velocity)))
        s.ring_lay(out, y, count(t - early + rng.normal(0, loose / 2)), velocity ** 1.5 * rng.uniform(0.92, 1.06))
    return out


# ---- held notes: strings and brass

class Section:
    """A section of strings or a horn: soft and loud recordings of the same notes, of which more of the loud is heard the louder it
    plays."""

    def __init__(self, pattern, soft='_v1', loud='_v[234]'):
        self.soft = Sampler(pattern, lambda name: re.search(soft, name))
        self.loud = Sampler(pattern, lambda name: re.search(loud, name))
        if not self.loud.rows:
            self.loud = self.soft


def sing(section, notes, n, seed, attack=0.14, release=0.30, early=0.06, swell=0.25, loose=0.02, sway=0.0):
    """Holds notes, each growing into its middle by `swell` and giving way to the next one. Notes that follow each other at once
    overlap, as with one bow. `sway` adds a slow vibrato (semitones) that comes late."""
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
            if sway:
                late = ease((c - 0.35) / 0.5)
                ratio = ratio * 2 ** (sway * late * np.sin(TAU * 5.1 * c + rng.uniform(0, 6)) / 12)
            x = longer(x, size * np.max(ratio) + 64)
            y += s.respeed(x, ratio, size) * gain[:, None]
        y *= (force ** 1.3)[:, None]
        y = s.fade(y, min(attack, 0.5 * length), min(release, 0.6 * size / SR))
        s.ring_lay(out, y, count(t - early + rng.normal(0, loose / 2)), rng.uniform(0.95, 1.05))
    return out


def longer(x, need):
    """A held note made long enough: its middle is played again, joined over half a second."""
    need = int(need)
    while len(x) < need:
        over = min(count(0.6), len(x) // 5)
        end = len(x) - count(0.5) if len(x) > count(3) else len(x)
        tail = x[int(end * 0.35):end]
        a = np.linspace(0, np.pi / 2, over)[:, None]
        x = np.concatenate([x[:end - over], x[end - over:end] * np.cos(a) + tail[:over] * np.sin(a), tail[over:]])
    return x


# ---- a flute with much breath, like one of bamboo

class Pipe:
    """Recorders and an orchestra flute for the high notes. What makes them bamboo is below: the way a note is begun and left."""

    def __init__(self):
        self.low = Sampler(PIPES + 'Baroque Tenor Recorder/Sustain/*.wav')
        self.bass = Sampler(PIPES + 'Baroque Bass Recorder/Sustain/*.wav')
        self.flute = Sampler(VSCO + 'Woodwinds/Flute/susNV/*.wav')


def breathe(pipe, notes, n, seed, air=0.35, flute=0.8, wood=0.6, deep=False, wide=0.0):
    """Styles: s begins below its note and slides up, g with a short grace note above. Each note begins straight and shakes late, and
    more slowly than a trained flute; its end sinks."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, style in sorted(notes):
        size = count(length + 0.28)
        c = np.arange(size) / SR
        late = ease((c - 0.55) / 0.7)
        rate = np.cumsum(4.3 + 0.7 * late + 0.3 * np.interp(c, np.linspace(0, c[-1], 9), rng.normal(size=9))) / SR
        shake = late * np.sin(TAU * rate)
        slide = {'s': -1.3, 'g': 0.0}.get(style, -0.22) * (1 - ease(c / (0.17 if style == 's' else 0.07)))
        if style == 'g':
            slide = 2.0 * (1 - ease((c - 0.075) / 0.03))
        sink = -0.35 * ease((c - length + 0.05) / 0.3)
        bend = 0.20 * shake + slide + sink + 0.03 * np.interp(c, np.linspace(0, c[-1], 25), rng.normal(size=25))
        y = np.zeros((size, 2))
        for sampler, gain in (((pipe.bass if deep else pipe.low), wood), (pipe.flute, flute)):
            x, base = sampler.get(midi)
            ratio = 2 ** ((midi - base + bend) / 12)
            y += gain * s.respeed(longer(x, size * ratio.max() + 64), ratio, size)
        # breath: noise that the pipe colours, strongest where the note begins, gone before the note is
        noise = rng.normal(size=size)
        hz = s.midi_hz(midi + bend)
        blow = 0.7 * s.sweep(noise, hz, 8) + 0.5 * s.sweep(noise, 2 * hz, 6) + 0.22 * s.sweep(noise, np.minimum(3.1 * hz, 4500), 4)
        blow = eq(blow, ('low', 3600, 0.6), ('low', 4200, 0.7))
        blow = blow / (np.sqrt(np.mean(blow ** 2)) + 1e-9) * 0.1
        begin = 1 + 1.6 * np.exp(-np.maximum(c - 0.03, 0) / 0.06)
        swell = 0.55 + 0.45 * np.sin(np.pi * np.clip(0.12 + 0.72 * c / length, 0, 1)) ** 1.2
        shape = swell * (1 + 0.16 * shake)
        gone = 1 - ease((c - 0.72 * length) / (0.28 * length + 0.1))
        y = y * shape[:, None] + (air * blow * begin * shape * (0.35 + 0.65 * gone))[:, None]
        y = eq(s.fade(y, 0.045, 0.27), ('low', 7000, 0.6)) * velocity ** 1.3
        s.ring_lay(out, y, count(t - 0.03 + rng.normal(0, 0.012)), 1.0)
    return out


# ---- the zither

def zither():
    where = 'vcsl/Chordophones/Zithers/Dan Tranh/'
    # the notes recorded with vibrato are pressed a whole tone up: too much for a tune, so that is done in `pluck`
    return {'n': Sampler(where + 'Normal/*.wav', lambda name: '_ff_' not in name), 't': Sampler(where + 'Tremolo/*.wav')}


def pluck(strings, notes, n, seed, loose=0.012, damp=None, bright=0.0, ring_on=0.9):
    """Plays the zither. Styles: n plain, v with vibrato, t tremolo, g grace note before."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, style in sorted(notes):
        x, base = strings['t' if style == 't' else 'n'].get(midi)
        c = np.arange(count(length + ring_on)) / SR
        if style == 'g':
            s.ring_lay(out, short(strings['n'], midi + 2, 0.07), count(t - 0.065), 0.5 * velocity ** 1.4)
        # the left hand presses the string behind its bridge: the note only ever goes up, less and less
        bend = 0 * c
        if style == 'v' or (style == 'n' and length > 1.4):
            turn = np.cumsum(5.2 - 0.9 * np.minimum(c, 2.0) / 2.0) / SR
            deep = (0.42 if style == 'v' else 0.16) * ease((c - 0.22) / 0.35) * np.exp(-np.maximum(c - 0.8, 0) / 1.1)
            bend = deep * (0.5 - 0.5 * np.cos(TAU * turn))
        # the string is a little sharp when it is plucked hard
        bend = bend + 0.10 * velocity * np.exp(-c / 0.05)
        ratio = 2 ** ((midi - base + bend) / 12)
        size = min(len(c), int(len(x) / ratio.max()) - 8)
        y = s.respeed(x, ratio[:size], size)
        if damp:
            y = y * s.fall(np.maximum(c[:size] - length, 0), damp)[:, None]
        # a soft pluck is a dark pluck
        y = eq(y, ('highshelf', 2400, 0.7, bright - 9 * (1 - velocity)))
        side = np.clip((midi - 66) / 26, -0.4, 0.4)
        y = s.fade(y, 0.0006, min(0.5, 0.5 * size / SR)) * np.array([1 - max(side, 0), 1 + min(side, 0)])
        s.ring_lay(out, y, count(t + rng.normal(0, loose)), velocity ** 1.4)
    return out


def short(sampler, midi, seconds):
    x, base = sampler.get(midi)
    return s.fade(s.respeed(x, 2 ** ((midi - base) / 12), count(seconds)), 0.0006, 0.02)


def drawn(strings, n, at, midis, seconds, seed, loud=0.5):
    """A finger drawn over the strings: note after note, faster and faster, so that the last one falls on `at`."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for k, midi in enumerate(midis):
        u = k / max(1, len(midis) - 1)
        x, base = strings['n'].get(midi)
        size = min(count(1.6), int(len(x) / 2 ** ((midi - base) / 12)) - 8)
        y = s.respeed(x, 2 ** ((midi - base) / 12), size) * s.fall(np.arange(size) / SR, 1.5)[:, None]
        t = at - seconds * (1 - u ** 0.85) + rng.normal(0, 0.004)
        y = s.pan(s.fade(y, 0.0006, 0.3).mean(1), 0.9 * u - 0.45)
        s.ring_lay(out, y, count(t), loud * (0.35 + 0.65 * u) * rng.uniform(0.8, 1.1))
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
            self.ready[path] = x / (np.abs(x).max() + 1e-9)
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
