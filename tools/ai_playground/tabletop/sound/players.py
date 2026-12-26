"""The players of the music: each turns a list of notes into sound, from recordings of single notes.

Notes are (seconds, length, midi, velocity, style). Everything is laid into a ring of n samples: what rings past the end of the loop is
heard at its beginning. Everything random comes from a seed.
"""
import os
import re

import numpy as np

import sound as s
from sound import SR, TAU, count, ease, eq


class Sampler:
    """Recordings named after their notes; every one is tuned, levelled and begun at its attack. The libraries call the C of 262 Hz
    C3, so that all of it is an octave up. `want` picks files by name. `bars` are those of a glockenspiel, whose tones are no whole
    multiples of each other."""

    def __init__(self, pattern, want=None, octaves=1, bars=False):
        self.rows, self.bars = {}, bars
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
    lead = count(3.0)
    return what(np.concatenate([x[-lead:], x]))[lead:]


# ---- short notes

def play(sampler, notes, n, seed, early=0.0, attack=0.0, release=0.12, dies=None, loose=0.008, dark=0.0, small=0):
    """Struck, plucked, blown short or bounced notes. `early` is how long the instrument needs to speak, `dark` takes the highs from soft
    ones. `small` reads a recording so many semitones lower and plays it faster: a smaller instrument."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for t, length, midi, velocity, *_ in sorted(notes):
        x, base = sampler.get(midi - small)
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


def sing(section, notes, n, seed, attack=0.14, release=0.30, early=0.06, swell=0.25, loose=0.02, sway=0.0, small=0):
    """Holds notes, each growing into its middle by `swell` and giving way to the next one. Notes that follow each other at once
    overlap, as with one bow. `sway` adds a slow vibrato (semitones) that comes late, `small` makes the instrument smaller, as in `play`."""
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
            x, base = part.get(midi - small)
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


# ---- the comb of a music box, the plates of a celesta

def chime(tone, notes, n, seed, loose=0.004, wide=0.35, low=60, high=96):
    """Lays the tones of things.py, which ring as long as they like. Low notes sit a little to the left, high ones to the right, as teeth do
    on their comb."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    made = {}
    for t, length, midi, velocity, *_ in sorted(notes):
        hard = round(velocity * 12) / 12
        if (midi, hard) not in made:
            made[midi, hard] = tone(midi, hard)
        x = made[midi, hard] * rng.uniform(0.94, 1.05)
        where = wide * (2 * np.clip((midi - low) / (high - low), 0, 1) - 1)
        s.ring_lay(out, s.pan(x, where), count(t + rng.normal(0, loose / 2)))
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
