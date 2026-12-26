"""The four monsters of the band and their helpers: each turns a list of notes into sound, from recordings.

Times are in seconds from the start of the song. Everything random comes from a seed, so a song always comes out alike.
"""
import glob
import os
import re

import numpy as np
from numba import njit

import sound as s
from sound import SR, TAU, count, db, ease, eq, lay


def files(pattern):
    found = sorted(glob.glob(os.path.join(s.DOWNLOADS, *pattern.split('/')), recursive=True))
    if not found:
        raise SystemExit(f'no recordings at {pattern}\nrun: python -I tools/ai_playground/band/music/fetch.py')
    return found


# ---- drums

class Drum:
    """One drum: for each microphone its recordings by how hard it was hit. `mics` is a list of (files, gain, pan or None
    for stereo)."""

    def __init__(self, mics, bus, power=1.0, longest=None, choke=None, dies=None):
        self.bus, self.power, self.longest, self.choke, self.dies = bus, power, longest, choke, dies
        self.mics = []
        for pattern, gain, where in mics:
            layers = {}
            for path in files(pattern):
                hard = int((re.search(r'_vl?(\d+)[_.]', path) or [0, 1])[1])
                turn = int((re.search(r'_rr(\d+)', path) or [0, 0])[1])
                layers.setdefault(hard, {})[turn] = path
            self.mics.append((layers, gain, where))
        self.hards = sorted(self.mics[0][0])
        self.turn = 0

    def hit(self, rng, velocity):
        """The stereo sound of one hit; `velocity` from 0 to 1 chooses the recording and trims it to an even curve."""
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
                out = lay(np.concatenate([out, np.zeros((max(0, len(x) - len(out)), 2))]), x, 0)
        if self.dies:
            # a blanket in the drum: after its blow it is gone within this time
            out *= s.fall(np.maximum(np.arange(len(out)) / SR - 0.05, 0), self.dies)[:, None]
        return s.fade(out, 0, min(0.05, 0.2 * len(out) / SR)) * rng.uniform(0.94, 1.04)


def rusty(dry=False, kick=0.6):
    """A big old rock kit, microphones close and above. `kick` is how long its kick rings."""
    k = 'rusty/Samples/'
    far = 0.35 if dry else 0.8

    def drum(folder, close, above, where, bus, **more):
        return Drum([(f'{k}{folder}/cl/*.flac', close, where), (f'{k}{folder}/oh/*.flac', above, None)], bus, **more)

    return {
        'kick': Drum([(k + 'kick_24/kick/kick/*.flac', 1.0, 0), (k + 'kick_24/kick/sn/*.flac', 0.5, 0),
                      (k + 'kick_24/kick/oh/*.flac', 0.5 * far, None)], 'kick', dies=kick),
        'snare': Drum([(k + 'snare_14/center/top/*.flac', 1.1, 0.03), (k + 'snare_14/center/btm/*.flac', -0.28, 0.03),
                       (k + 'snare_14/center/oh/*.flac', far, None)], 'snare'),
        'rim': Drum([(k + 'snare_14/rimshot/top/*.flac', 0.9, 0.03), (k + 'snare_14/rimshot/btm/*.flac', -0.25, 0.03),
                     (k + 'snare_14/rimshot/oh/*.flac', far, None)], 'snare'),
        'stick': Drum([(k + 'snare_14/sidestick/top/*.flac', 0.9, 0.03), (k + 'snare_14/sidestick/oh/*.flac', far, None)], 'snare'),
        'hat': drum('hihat_14/tc', 0.8, far, 0.35, 'hats', choke='hat', longest=0.7),
        'loose': drum('hihat_14/lc', 0.7, far, 0.35, 'hats', choke='hat', longest=1.2),
        'half': drum('hihat_14/ho', 0.6, far, 0.35, 'hats', choke='hat', longest=2.0),
        'open': drum('hihat_14/open', 0.65, far, 0.35, 'hats', choke='hat', longest=2.5),
        'chik': drum('hihat_14/chik', 0.8, far, 0.35, 'hats', choke='hat', longest=0.7),
        'tom1': drum('tom_14/center', 1.0, far, 0.35, 'toms', longest=1.6),
        'tom2': drum('tom_15/center', 1.0, far, 0.05, 'toms', longest=1.6),
        'tom3': drum('tom_18/center', 0.9, far, -0.35, 'toms', longest=1.6),
        'tom4': drum('tom_22/center', 0.9, far, -0.55, 'toms', longest=1.8),
        'crash': drum('crash_17/cr', 0.5, 1.0, -0.4, 'metal', longest=5.0),
        'crash2': drum('crash_sizzle_17/cr', 0.7, 2.2, 0.45, 'metal', longest=5.0),
        'china': drum('china_18/cn', 0.6, 1.2, 0.6, 'metal', longest=3.5),
        'ride': drum('ride_22/rd', 0.7, 1.0, -0.5, 'metal', longest=3.0),
        'bell': drum('ride_22/bl', 0.6, 0.7, -0.5, 'metal', longest=3.0),
    }


def jazz():
    """A small old jazz kit in a wooden room."""
    def drum(piece, kind, close, own, bus, above=1.0, room=0.5, **more):
        k = 'jazz/Samples/'
        mics = [(f'{k}{own}/{piece}/{own}_{piece}_{kind}_vl*.flac', close, 0.0),
                (f'{k}oh/{piece}/oh_{piece}_{kind}_vl*.flac', above, None),
                (f'{k}room/{piece}/room_{piece}_{kind}_vl*.flac', room, None)]
        return Drum(mics, bus, **more)

    return {
        'kick': drum('kick', 'snoff', 1.2, 'kickmic', 'kick', 0.7, 0.4, dies=0.4),
        'snare': drum('snare', 'center', 1.0, 'snaremic', 'snare', 0.9, 0.5),
        'rim': drum('snare', 'rimshot', 1.0, 'snaremic', 'snare', 0.9, 0.5),
        'stick': drum('snare', 'crossstick', 1.0, 'snaremic', 'snare', 1.0, 0.6),
        'buzz': drum('snare', 'buzz', 1.0, 'snaremic', 'snare', 0.9, 0.5),
        'flam': drum('snare', 'flam', 1.0, 'snaremic', 'snare', 0.9, 0.5),
        'hat': drum('hh', 'closed', 0.5, 'snaremic', 'hats', 1.0, 0.3, choke='hat', longest=0.8),
        'half': drum('hh', 'half', 0.5, 'snaremic', 'hats', 1.0, 0.3, choke='hat', longest=2.0),
        'open': drum('hh', 'open', 0.5, 'snaremic', 'hats', 1.0, 0.3, choke='hat', longest=2.5),
        'chik': drum('hh', 'pedal', 0.6, 'snaremic', 'hats', 1.0, 0.3, choke='hat', longest=0.8),
        'tom1': drum('htom', 'center', 1.0, 'snaremic', 'toms', 1.0, 0.5, longest=1.8),
        'tom3': drum('ltom', 'center', 1.0, 'kickmic', 'toms', 1.0, 0.5, longest=1.8),
        'crash': drum('crash', 'crash', 0.3, 'snaremic', 'metal', 1.0, 0.5, longest=5.0),
        'crash2': drum('crash', 'sizzle', 0.3, 'snaremic', 'metal', 1.0, 0.5, longest=5.0),
        'ride': drum('ride', 'ride', 0.3, 'snaremic', 'metal', 1.0, 0.4, longest=3.5),
        'bell': drum('ride', 'bell', 0.3, 'snaremic', 'metal', 1.0, 0.4, longest=3.5),
    }


def drum(kit, hits, n, seed):
    """Plays (seconds, piece, velocity) and gives the kit's groups apart, each stereo."""
    rng = np.random.default_rng(seed)
    out = {}
    hits = sorted(hits)
    for k, (t, piece, velocity) in enumerate(hits):
        it = kit[piece]
        x = it.hit(rng, velocity)
        if it.choke:
            # the next touch of the same cymbal ends this one
            after = next((u for u, p, _ in hits[k + 1:] if kit[p].choke == it.choke and u > t + 0.001), None)
            if after is not None and count(after - t) < len(x):
                x = s.fade(x[:count(after - t) + count(0.012)], 0, 0.014)
        lay(out.setdefault(it.bus, np.zeros((n, 2))), x, count(t))
    return out


def small():
    """Things shaken, scraped and clapped by whoever has a hand free."""
    k, b = 'jazz/Samples/perc/', 'body/Samples/body/'

    def thing(pattern, where, gain=1.0, power=1.0, **more):
        return Drum([(f'{k}close/{pattern}', gain, where), (f'{k}oh/{pattern.replace("_Close", "_Overhead")}', 0.7 * gain, None)],
                    'small', power, **more)

    return {
        'snap': Drum([(b + 'snap_l_rr*.wav', 1.6, -0.5), (b + 'snap_r_rr*.wav', 1.6, 0.5)], 'small'),
        'clap': Drum([(b + 'handclap_vl*_rr[1-4].wav', 1.0, -0.4), (b + 'fingerclap_vl*_rr[1-4].wav', 1.0, 0.4),
                      ('vcsl/Idiophones/Struck Idiophones/Claps/Clap_rr*.wav', 0.8, None)], 'small'),
        'stomp': Drum([(b + 'stomp_l_vl*_rr[1-4].wav', 1.2, -0.2), (b + 'stomp_r_vl*_rr[1-4].wav', 1.2, 0.2)], 'small'),
        'tambourine': thing('tambourine/Tamb1_Shake_rr*_Close.wav', 0.55, longest=0.22),
        'shaker': thing('shaker/LShaker_Shake1D_rr*_Close.wav', -0.55, 1.5, longest=0.12),
        'cowbell': thing('cowbell/Cowbell1_Normal_v*_rr*_Close.wav', 0.3, 0.6),
        'frog': thing('guiro/Guiro_Med_rr*_Close.wav', -0.6),
        'frogs': thing('guiro/Guiro_Fast_rr*_Close.wav', 0.6),
        'vibraslap': thing('vibraslap/Vibraslap1_1_Hit_71_127_rr*_Close.wav', 0.4, longest=2.0),
        'block': Drum([('jazz/Samples/perc/oh/woodblock/woodblock_lo_vl*.wav', 1.0, -0.3)], 'small'),
        'anvil': Drum([('vcsl/Idiophones/Struck Idiophones/Anvil/Anvil_Hit1_v*.wav', 1.0, 0.3)], 'small'),
        'flexatone': Drum([('vcsl/Idiophones/Struck Idiophones/Flexatone/flexatone1.wav', 1.0, 0.5)], 'small'),
        'timpani': Drum([('vcsl/Membranophones/Struck Membranophones/Timpani 1/Hit/Timpani3_Hit_v*.wav', 1.0, None)], 'small',
                        longest=3.0),
        'hey': Drum([('orks/samples/misc/hey_rr*.wav', 1.0, -0.4), ('orks/samples/misc/oi_rr*.wav', 0.8, 0.4),
                     ('orks/samples/misc/ey_rr*.wav', 0.8, 0.0)], 'small', longest=0.9),
        'swell': Drum([('vcsl/Idiophones/Struck Idiophones/Suspended Cymbal 1/susCymb1_cresc_4s.wav', 1.0, None)], 'small'),
        'swells': Drum([('vcsl/Idiophones/Struck Idiophones/Suspended Cymbal 1/susCymb1_cresc_2s.wav', 1.0, None)], 'small'),
    }


# ---- strings that were recorded note by note

class Strings:
    """Recordings of single notes, found by the note and by how hard it was played."""

    def __init__(self, rows, slack=False):
        # rows: (midi, layer, turn, path); a slack string starts sharp when it is hit and slides down to its note
        self.notes, self.slack = {}, slack
        for midi, layer, turn, path in rows:
            self.notes.setdefault(layer, {}).setdefault(midi, []).append((turn, path))
        self.used = {}
        self.ready = {}

    def get(self, midi, layer, spread=0):
        """The nearest recording (up to `spread` further away for variety), begun at its attack: (sound, its midi or its midi over time)."""
        near = min(self.notes[layer], key=lambda m: (abs(m - midi + 0.1), m))
        turns = sorted(self.notes[layer][near])
        k = self.used.get((layer, near), -1) + 1
        self.used[layer, near] = k
        path = turns[k % len(turns)][1]
        if path not in self.ready:
            x = s.read(path).mean(1)
            x = x[s.onset(x, 0.2):]
            off, slide, time = _tuning(path, x, near, self.slack)
            if self.slack:
                # most of the slide is taken out again, a little of it is the sound of slapping
                off = off + 0.8 * slide * np.exp(-np.arange(len(x)) / SR / time)
            self.ready[path] = (s.fade(x, 0.0008), near + off)
        return self.ready[path]


_TUNED = {}


def _tuning(path, x, near, slack):
    """How far a recording is from the note it is named after, how much further at its start, and how fast that goes away."""
    if path not in _TUNED:
        hz = s.midi_hz(near)
        part = x[:count(1.6)] if slack else x[count(0.12):count(1.4)]
        _TUNED[path] = 0.0, 0.0, 1.0
        if len(part) > 0.2 * SR:
            t, m, unsure = s.pitch(part, hz * 0.7, hz * 1.5, 0.02, 4096 if slack else 3072)
            good = (unsure < (0.35 if slack else 0.12)) & (np.abs(m - near) < 1.2)
            t, m = t[good], m[good] - near
            if len(m) > 3 and not slack:
                _TUNED[path] = float(np.median(m)), 0.0, 1.0
            elif len(m) > 6:
                best = None
                for time in (0.08, 0.15, 0.3, 0.6, 1.2):
                    shape = np.stack([np.ones(len(t)), np.exp(-t / time)], 1)
                    fit, *_ = np.linalg.lstsq(shape, m, rcond=None)
                    miss = float(np.mean(np.abs(shape @ fit - m)))
                    if best is None or miss < best[0]:
                        best = miss, float(fit[0]), float(fit[1]), time
                _TUNED[path] = best[1:]
    return _TUNED[path]


def bass_strings():
    rows = []
    for folder, layers in (('sustain', ('pp', 'p', 'f', 'ff')), ('staccato', ('staccato',))):
        for path in files(f'bass/{folder}/*.wav'):
            name, layer, turn = re.match(r'([a-g]b?\d)_(\w+)_rr(\d)', os.path.basename(path)).groups()
            rows.append((s.note(name) - 12, layer, int(turn), path))
    return Strings(rows, slack=True)


def guitar_strings():
    rows = []
    for path in files('guitar/samples/bridge/*.wav'):
        name, soft, turn = re.match(r'([A-G]#?\d)_s\d(_soft)?_(\d+)', os.path.basename(path)).groups()
        rows.append((s.note(name), 'soft' if soft else 'hard', int(turn), path))
    return Strings(rows)


def curve_of(rng, n, midi, base, style, bend=0.0, depth=0.0, rate=5.6, begin=0.25):
    """How fast to play a recording of `base` for a note of `midi`, with what the left hand does to it."""
    t = np.arange(n) / SR
    m = np.full(n, midi, float) - (np.pad(base, (0, max(0, n - len(base))), 'edge')[:n] if np.ndim(base) else base)
    if bend:
        # pushed up into the note, or slid from another
        m += bend * (1 - ease((t - 0.03) / (0.045 + 0.02 * abs(bend))))
    if depth:
        m += depth * ease((t - begin) / 0.25) * (np.sin(TAU * rate * (t - begin) + rng.uniform(-0.3, 0.3)))
    return 2 ** (m / 12)


def bass(strings, notes, n, seed):
    """Plays (seconds, length, midi, velocity, style) on one string: style f finger, s slap, p pop, x dead, g slid up into.
    Gives the bare pickup and, apart, the clicks of slapping."""
    rng = np.random.default_rng(seed)
    out, click = np.zeros(n), np.zeros(n)
    notes = sorted(notes)
    for k, (t, length, midi, velocity, style) in enumerate(notes):
        after = notes[k + 1][0] - t if k + 1 < len(notes) else 9
        length = min(length, after)
        size = count(length) + count(0.05)
        layer = {'f': 'f' if velocity > 0.55 else 'p', 'g': 'f', 's': 'ff', 'p': 'ff', 'x': 'ff'}[style]
        x, base = strings.get(midi, layer)
        ratio = curve_of(rng, size, midi, base, style, bend=-3.0 if style == 'g' else 0.0,
                         depth=0.12 if length > 0.7 else 0)
        y = s.respeed(x, ratio, size)
        y /= np.max(np.abs(y[:count(0.25)])) + 1e-9
        if style == 'x':
            y = eq(y, ('low', 900)) * s.fall(np.arange(size) / SR, 0.09)
        if style == 'p':
            y = eq(y, ('high', 150), ('peak', 2200, 0.8, 7))
        y = s.fade(y, 0.0004, 0.035 if length > 0.12 else 0.02) * (0.35 + 0.65 * velocity)
        lay(out, y, count(t))
        if style in 'spx':
            c, base = strings.get(midi, 'staccato')
            c = eq(c, ('high', 900), ('peak', 2600, 0.9, 6)) * s.fall(np.arange(len(c)) / SR, 0.12)
            lay(click, c, count(t), (0.3 + 0.7 * velocity) * (0.8 if style == 'x' else 1))
    return out, click


def wah(x, low=280, high=2300, q=3.2, attack=0.006, release=0.16, sense=1.0, key=None):
    """A filter that opens with every note: what makes a bass sound like mud."""
    e = s.follow(x if key is None else key, attack, release)
    e = np.clip(sense * e / (np.percentile(e, 98) + 1e-9), 0, 1)
    return _sweep(x, low * (high / low) ** e, q)


@njit(cache=True)
def _sweep(x, f, q):
    """A state variable filter whose frequency moves: half its low and all its band output."""
    out = np.empty(len(x))
    a = b = 0.0
    for i in range(len(x)):
        g = np.tan(np.pi * min(f[i], 12000.0) / 44100)
        k = 1 / q
        h = (x[i] - (g + k) * a - b) / (1 + g * (g + k))
        band = g * h + a
        a = g * h + band
        low = g * band + b
        b = g * band + low
        out[i] = low + 0.8 * band
    return out


def guitar(strings, notes, n, seed, spread=0.0, detune=0.0, pick=0.4):
    """Plays (seconds, length, midi, velocity, style) and gives the bare pickup.

    Styles: o let ring, m palm on the bridge, x dead scratch, v with vibrato, b bent up a whole tone into the note,
    h bent up a half, s slid into from below, d slid down away from. `spread` is how unevenly a second player follows."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    for t, length, midi, velocity, style in sorted(notes):
        t += rng.normal(0, spread) if spread else 0
        x, base = strings.get(midi, 'soft' if velocity < 0.45 and midi < 73 else 'hard')
        size = count(length + 0.05)
        lean = {'b': -2.0, 'h': -1.0, 's': -3.0}.get(style, 0)
        ratio = curve_of(rng, size, midi + detune + rng.normal(0, 0.02), base, style, lean,
                         0.32 if style in 'vb' and length > 0.35 else 0.0, 5.4, 0.18 if length < 0.8 else 0.3)
        if style == 'd':
            ratio *= 2 ** (-5 / 12 * ease((np.arange(size) / SR - 0.55 * length) / (0.45 * length)))
        y = s.respeed(x, ratio, size)
        y /= np.sqrt(np.mean(y[:count(0.12)] ** 2)) * 5 + 1e-9
        at = np.arange(size) / SR
        if style == 'm':
            dull = eq(y, ('low', 700), ('low', 1500))
            y = (0.5 * y * s.fall(at, 0.045) + dull * s.fall(at, 0.26 if midi < 52 else 0.2)) * 1.25
        elif style == 'x':
            y = eq(y, ('high', 700)) * s.fall(at, 0.05)
        # the pick itself
        y *= 1 + pick * np.exp(-at / 0.006)
        y = s.fade(y, 0.0004, min(0.03, 0.3 * length))
        lay(out, y * (0.3 + 0.7 * velocity), count(t))
    return out


def low_end(x, click, dirt=0.25, snap=0.4):
    """The bass amplifier: the lowest octaves pressed even and left clean, what growls above them, the clicks of the fingers."""
    low = s.press(eq(x, ('low', 170), ('low', 170)), -24, 6, 0.004, 0.12, makeup=6)
    high = eq(s.press(x, -20, 4, 0.003, 0.1), ('high', 170))
    out = low + 0.6 * high + dirt * eq(s.bend(3 * high, 2.0, 0.2), ('low', 3500)) + snap * eq(click, ('low', 8000))
    return s.convolve(out, s.leaning(out, s.BASS_CURVE, 0.8, 9))


CABINET = {40: -40, 70: -14, 95: -2, 125: 2.5, 180: 1, 300: -1.5, 450: -3, 700: -2, 1100: 0, 1700: 1.5, 2500: 4, 3300: 4.5, 4200: 0,
           5000: -7, 6200: -16, 8000: -28, 11000: -45, 20000: -70}
SMALL_CABINET = {40: -40, 80: -14, 120: -3, 180: 1, 300: 1, 500: 0, 900: -1, 1500: 0, 2300: 3, 3400: 4, 4700: 1, 5600: -5, 7000: -14,
                 9000: -24, 12000: -38, 20000: -60}


def amp(x, gain, kind='heavy', seed=0):
    """A valve amplifier and its loudspeaker. `gain` in dB is how hard the pickup drives it."""
    x = eq(x, ('high', 70 if kind == 'clean' else 95), ('peak', 750, 0.6, 5 if kind in ('heavy', 'lead') else 1.5), ('low', 9000))
    if kind == 'clean':
        y = s.bend(x, db(gain), 0.12, 4)
        y = eq(y, ('peak', 500, 0.8, -2.5), ('highshelf', 2500, 0.7, 3))
    elif kind == 'crunch':
        y = s.bend(eq(x, ('high', 130)), db(gain), 0.25, 4)
        y = s.bend(eq(y, ('high', 90), ('low', 7500)), 1.7, -0.15, 4)
    else:
        # several valves in a row, the lows kept out of the first ones so that chords stay tight
        y = s.bend(eq(x, ('high', 150)), db(gain - 14), 0.1, 4)
        y = s.bend(eq(y, ('high', 60), ('low', 8000)), db(10), 0.3, 8)
        y = s.bend(eq(y, ('high', 40), ('low', 7000)), db(5), -0.2, 4)
        y = eq(y, ('peak', 450, 0.9, -4.5 if kind == 'heavy' else -1), ('peak', 1600, 0.8, 0 if kind == 'heavy' else 2.5))
    box = s.minimum(CABINET if kind in ('heavy', 'lead') else SMALL_CABINET, 2048, 1.3, seed + 11)
    return s.convolve(y, box)


# ---- the singer: a real voice taken apart into its single pulses and put together again on any note

FORMANTS = {  # how the mouth stands: resonances in Hz, their widths, their levels in dB
    'a': ((690, 1080, 2550, 3200), (90, 110, 160, 220), (0, -4, -14, -18)),
    'o': ((480, 830, 2450, 3150), (75, 95, 160, 220), (0, -5, -20, -24)),
    'u': ((330, 700, 2350, 3050), (65, 85, 160, 220), (0, -10, -30, -33)),
    'e': ((480, 1720, 2500, 3300), (75, 120, 160, 220), (0, -9, -13, -17)),
    'i': ((290, 2150, 2800, 3400), (60, 120, 160, 220), (0, -15, -15, -20)),
    'm': ((250, 1000, 2200, 3000), (60, 260, 300, 320), (0, -24, -32, -36)),
}
VOWELS = 'aouei' + 'm'
GRAIN = 1400


def _mouth(vowel, f):
    """The spectrum a mouth gives a voice, in dB."""
    out = np.full(len(f), 1e-3)
    for at, wide, gain in zip(*FORMANTS[vowel]):
        out += db(gain) / np.sqrt(1 + ((f - at) / wide) ** 2)
    return 20 * np.log10(out)


class Voice:
    """The pulses of some of the recorded notes, one set per vowel. `throat` above 1 is a smaller throat."""
    kept = {}

    @classmethod
    def get(cls, name, throat):
        key = name, round(throat, 3)
        if key not in cls.kept:
            cls.kept[key] = cls(*key)
        return cls.kept[key]

    def __init__(self, name, throat):
        x = s.read(f'vocal/Samples/vowel_sustain/a/vowel_a_{name}.wav').mean(1)
        x = eq(x, ('high', 45))[count(0.35):-count(0.9)]
        t, m, unsure = s.pitch(x, 55, 280, 0.01, 1400)
        good = unsure < 0.2
        hz = np.interp(np.arange(len(x)) / SR, t[good], s.midi_hz(m[good]))
        centre = np.median(hz)
        # the lowest harmonic alone is nearly a sine: each of its turns is one pulse of the throat
        base = eq(x, ('low', 1.15 * centre), ('low', 1.15 * centre))
        base = eq(base[::-1], ('low', 1.15 * centre), ('high', 0.6 * centre))[::-1]
        up = np.nonzero((base[:-1] < 0) & (base[1:] >= 0))[0]
        up = up + base[up] / (base[up] - base[up + 1])
        period = SR / np.interp(up, np.arange(len(hz)), hz)
        # where in the turn the pulse is: there the window catches the most
        e = eq(np.abs(eq(x, ('high', 400))), ('low', 3 * centre))
        shares = np.arange(0, 1, 0.05)
        best = shares[int(np.argmax([np.mean(np.interp(up + c * period, np.arange(len(e)), e)) for c in shares]))]
        marks = up + best * period
        keep = (marks > GRAIN) & (marks < len(x) - GRAIN)
        marks, period = marks[keep], period[keep]
        half = GRAIN // 2
        grid = np.arange(GRAIN) - half
        # the lowest harmonic doesn't tell the moment well enough for the high ones: each pulse is moved until it fits those before
        sharp = eq(x, ('high', 700), ('low', 5000))
        look = np.arange(-160, 161)
        model = None
        for turn in range(2):
            for k in range(len(marks)):
                here = s.warp(sharp, marks[k] + look)
                if model is not None:
                    fit = np.correlate(here, model[40:-40], 'valid') / (np.linalg.norm(here) + 1e-9)
                    best = int(np.clip(np.argmax(fit * (1 - 0.004 * np.abs(np.arange(81) - 40))), 1, 79))
                    a, b, c = fit[best - 1:best + 2]
                    move = best - 40 + 0.5 * (a - c) / (a - 2 * b + c - 1e-12)
                    marks[k] += np.clip(move, -40, 40)
                    here = s.warp(sharp, marks[k] + look)
                model = here if model is None else 0.85 * model + 0.15 * here * np.linalg.norm(model) / (np.linalg.norm(here) + 1e-9)
        raw = np.empty((len(marks), GRAIN))
        for k, (at, p) in enumerate(zip(marks, period)):
            raw[k] = s.warp(x, at + grid * throat) * np.where(np.abs(grid * throat) < p, 0.5 + 0.5 * np.cos(np.pi * grid * throat / p), 0)
        size = np.sqrt(np.mean(raw ** 2, 1))
        raw *= (np.median(size) / size)[:, None] ** 0.7
        self.period = float(np.median(period))
        f = np.fft.rfftfreq(GRAIN, 1 / SR) / throat
        spectra = np.fft.rfft(raw, axis=1)
        plain = _mouth('a', f)
        window = ease((half - np.abs(grid)) / 120)
        self.pulses = np.empty((len(VOWELS), len(marks), GRAIN))
        for k, vowel in enumerate(VOWELS):
            turned = np.fft.irfft(spectra * db(np.clip(_mouth(vowel, f) - plain, -34, 20)), GRAIN, axis=1) * window
            self.pulses[k] = turned
        # every vowel as loud as the ear hears it, more or less, measured on a note in the middle
        ear = lambda x: eq(x, ('high', 350, 0.5), ('highshelf', 2000, 0.7, 4))
        for k, vowel in enumerate(VOWELS):
            only = np.tile(np.eye(len(VOWELS))[k], (1100, 1))
            tone = ear(_sing(np.zeros(SR), np.full(SR, 392.0), only, self.pulses, self.period, 0.3, 1))[SR // 4:]
            self.pulses[k] *= (0.7 if vowel in 'um' else 1) * 0.12 / np.sqrt(np.mean(tone ** 2))


@njit(cache=True, fastmath=True)
def _sing(out, hz, mix, pulses, period, start, seedling):
    """Lays pulse after pulse at the pitch `hz`; `mix` is how much of each vowel there is, sampled 1000 times a second."""
    np.random.seed(seedling)
    kinds, many, size = pulses.shape
    at, source, way = 10.0, start * (many - 2), 1.0
    while at < len(out) - 2:
        i = int(at)
        f = hz[i] * (1 + 0.0006 * np.random.randn())
        step = 44100 / f
        j = int(source)
        r = source - j
        first = i - size // 2
        shift = at - i
        gain = step / period
        row = min(i // 44, len(mix) - 1)
        for k in range(kinds):
            w = mix[row, k] * gain
            if w < 1e-4:
                continue
            p, q = pulses[k, j], pulses[k, j + 1]
            for n in range(1, size):
                m = first + n
                if 0 <= m < len(out):
                    a = p[n] * (1 - shift) + p[n - 1] * shift
                    b = q[n] * (1 - shift) + q[n - 1] * shift
                    out[m] += w * (a * (1 - r) + b * r)
        source += way * step / period
        if source > many - 3:
            source, way = many - 3.0, -1.0
        elif source < 0:
            source, way = 0.0, 1.0
        at += step
    return out


CONSONANTS = {  # the mouth it starts from, how long it takes to open, how long it is shut before, the noise when it opens
    '': (None, 0.0, 0.0, 0.0), 'h': (None, 0.0, 0.05, 0.10), 'd': ('i', 0.04, 0.03, 0.32), 'b': ('u', 0.035, 0.035, 0.2),
    'w': ('u', 0.11, 0.0, 0.0), 'y': ('i', 0.10, 0.0, 0.0), 'l': ('m', 0.05, 0.0, 0.0), 'n': ('m', 0.045, 0.0, 0.0),
    't': (None, 0.0, 0.045, 0.5),
}
# a voice needs a moment until it is heard as begun, longer after a breath than after a consonant (measured, seconds)
EARLY = {'h': 0.025, 'w': 0.017, '-': -0.007, 'd': 0.008, 'b': 0.006, 't': 0.008}


def sing(notes, n, seed, throat=1.17, source='f4', vibrato=0.42, glide=0.07, late=0.0, spread=0.0, detune=0.0, breath=0.003,
         rate=5.5, soft=1.0):
    """One singer. Notes are (seconds, length, midi, velocity, syllable), the syllable being an optional consonant and a vowel;
    one that begins with - is drawn over from the note before without a new start."""
    rng = np.random.default_rng(seed)
    voice = Voice.get(source, throat)
    hz = np.zeros(n)
    loud = np.zeros(n)
    noise = np.zeros(n)
    rows = n // 44 + 2
    mix = np.zeros((rows, len(VOWELS)))
    mix[:, 0] = 1
    clock = np.arange(rows) * 44 / SR
    notes = sorted(notes)
    melody = np.zeros(n)
    before = None
    wobble = np.zeros(n)
    for k, (t, length, midi, velocity, syllable) in enumerate(notes):
        t = t - EARLY.get(syllable[0], 0.014) + late + (rng.normal(0, spread) if spread else 0)
        drawn = syllable.startswith('-')
        syllable = syllable.lstrip('-')
        head, vowel = syllable[:-1], syllable[-1]
        begin, open_in, shut, burst = CONSONANTS[head]
        a, b = count(t), min(n, count(t + length))
        joined = before is not None and a - before[1] < count(0.05)
        scoop = 0.0 if joined else -rng.uniform(0.6, 1.4)
        melody[a:] = midi
        rise = count(glide if joined else 0.05)
        first = max(0, a - int(0.75 * rise))
        old = before[2] if joined else midi + scoop
        last = min(n, first + rise)
        melody[first:last] = old + (midi - old) * ease(np.arange(last - first) / rise)
        # loudness: attack before the beat's end, a slight swell while it lasts, a soft end
        tail = count(0.09)
        size = b - a + tail
        at = np.arange(size) / SR
        gate = ease((b - a + tail - np.arange(size)) / tail)
        swell = 1 + 0.18 * np.sin(np.pi * np.clip(at / max(length, 0.01), 0, 1)) * (length > 0.4)
        swell = swell * (1 + 0.28 * np.exp(-at / 0.05))
        attack = 0.022 if head in 'dbt' and head else 0.045
        wave = velocity * soft * swell * gate
        dip = count(0.03)
        if joined and drawn:
            loud[a:min(n, a + size)] = wave[:max(0, min(n, a + size) - a)]
        else:
            wave[:count(attack)] *= ease(np.arange(count(attack)) / count(attack)) * 0.9 + 0.1
            loud[max(0, a - dip - count(shut)):a] *= np.linspace(1, 0.05, a - max(0, a - dip - count(shut)))
            loud[a:min(n, a + size)] = wave[:max(0, min(n, a + size) - a)]
        if burst:
            m = count(0.05)
            p = rng.normal(size=m) * s.fall(np.arange(m) / SR, 0.028 if head != 'h' else 0.09)
            p = eq(p, ('high', 2500 if head in 'dt' else 700), ('low', 7000 if head in 'dt' else 2500))
            lay(noise, p, a - count(0.006), burst * velocity * soft * 0.35)
        # vibrato comes in once the note stands
        size = b - a
        if size > count(0.22):
            at = np.arange(size) / SR
            wander = np.cumsum(rng.normal(0, 0.012, size // 441 + 2))
            turn = np.cumsum(rate * (1 + 0.05 * np.interp(np.arange(size) / 441, np.arange(len(wander)), wander))) / SR
            come = ease((at - 0.12) / 0.3) if not joined or length > 0.5 else ease((at - 0.05) / 0.2)
            leave = ease((size / SR - at) / 0.06)
            wobble[a:b] = come * leave * np.sin(TAU * turn + rng.uniform(-0.5, 0.5)) * (1 if length > 0.45 else 0.5)
        # the mouth
        goal = np.eye(len(VOWELS))[VOWELS.index(vowel)]
        here = clock >= t - 0.02
        old_mix = mix[max(0, np.searchsorted(clock, t - 0.02) - 1)].copy()
        if begin:
            old_mix = np.eye(len(VOWELS))[VOWELS.index(begin)]
        part = ease((clock[here] - (t - 0.02)) / max(open_in, 0.05))[:, None]
        mix[here] = old_mix * (1 - part) + goal * part
        before = (a, b, midi)
    drift = np.interp(np.arange(n), np.arange(0, n + SR, SR // 3), np.cumsum(rng.normal(0, 0.02, n // (SR // 3) + 4))[:n // (SR // 3) + 4]
                      [:len(np.arange(0, n + SR, SR // 3))])
    drift -= np.convolve(drift[::100], np.ones(441) / 441, 'same').repeat(100)[:n] if n > 88200 else 0
    melody[melody == 0] = notes[0][2] if notes else 60
    hz = s.midi_hz(melody + detune + 0.5 * np.clip(drift, -0.15, 0.15) + vibrato * wobble)
    out = _sing(np.zeros(n), hz, mix, voice.pulses, voice.period, float(rng.uniform(0.05, 0.6)), seed)
    air = eq(rng.normal(size=n), ('high', 900), ('peak', 2800 * throat, 1.0, 8), ('low', 7000))
    # louder is brighter
    e = eq(loud, ('low', 60))
    dark = eq(out, ('highshelf', 1900, 0.6, -9))
    out = (dark + (out - dark) * np.clip(e, 0, 1.3)) * e * (1 + 0.10 * vibrato / 0.42 * wobble) + breath * air * e + 0.3 * noise
    return eq(out, ('high', 130), ('highshelf', 1500, 0.7, 7), ('peak', 2700 * throat, 1.4, 6))


def choir(notes, n, seed, singers=8, low=1.0, high=1.24, sources=('d4', 'e4', 'f4', 'g4', 'a4', 'c4'), wide=0.9, **more):
    """Several singers with throats of different sizes, none quite together, spread from side to side."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for k in range(singers):
        x = sing(notes, n, seed * 100 + k, throat=low + (high - low) * (k + 0.5) / singers, source=sources[k % len(sources)],
                 vibrato=rng.uniform(0.18, 0.42), rate=rng.uniform(4.9, 6.1), spread=0.005, late=rng.uniform(-0.006, 0.006),
                 detune=rng.normal(0, 0.07), breath=0.004, **more)
        out += s.pan(x, wide * (2 * ((k * 0.618) % 1) - 1))
    return out / np.sqrt(singers)


# ---- helpers of the band: keys, bows and brass

class Sampler:
    """Recordings named after their notes; every note is levelled, tuned and begun at its attack."""

    def __init__(self, pattern, shift, layer=None, floor=-60):
        self.rows = {}
        for path in files(pattern):
            found = re.search(r'[_ ]([A-G]#?)(-?\d)[_.]', os.path.basename(path))
            if not found or (layer and layer not in os.path.basename(path)):
                continue
            midi = s.note(found.group(1) + found.group(2)) + shift
            self.rows.setdefault(midi, []).append(path)
        self.used, self.ready = {}, {}

    def get(self, midi):
        near = min(self.rows, key=lambda m: (abs(m - midi - 0.1), m))
        k = self.used[near] = self.used.get(near, -1) + 1
        path = self.rows[near][k % len(self.rows[near])]
        if path not in self.ready:
            x = s.read(path, 2)
            x = x[s.onset(x, 0.12):]
            m = x.mean(1)
            _, found, unsure = s.pitch(m[count(0.08):count(0.9)], 30, 2400, 0.05, 2048)
            real = float(near)
            if len(found) and np.median(unsure) < 0.1:
                real = float(np.median(found[unsure < 0.1]))
                if abs(real - near) > 0.7 and abs(real - near - 12 * round((real - near) / 12)) < 0.3:
                    real = near + (real - near - 12 * round((real - near) / 12))
            self.ready[path] = x / (np.sqrt(np.mean(m[:count(0.5)] ** 2)) + 1e-9) * 0.1, real
        return self.ready[path]

    def play(self, notes, n, seed, early=0.0, attack=0.0, release=0.12, fade=None):
        """(seconds, length, midi, velocity)...; `early` is how long the instrument needs to speak."""
        rng = np.random.default_rng(seed)
        out = np.zeros((n, 2))
        for t, length, midi, velocity, *_ in sorted(notes):
            x, base = self.get(midi)
            size = count(length + release)
            y = s.respeed(x, 2 ** ((midi - base) / 12), size)
            y = s.fade(y, max(attack, 0.001), release)
            if fade:
                y *= s.fall(np.arange(size) / SR, fade)[:, None]
            lay(out, y, count(t - early + rng.normal(0, 0.002)), velocity)
        return out


class Font:
    """Instruments out of a SoundFont 2 file: as much of the format as these songs need."""

    def __init__(self, path='fluid/FluidR3_GM.sf2'):
        full = os.path.join(s.DOWNLOADS, *path.split('/'))
        if not os.path.exists(full):
            raise SystemExit(f'missing {full}\nrun: python -I tools/ai_playground/band/music/fetch.py')
        raw = np.memmap(full, np.uint8, 'r')
        self.parts = {}
        self._chunks(raw, 12, len(raw))
        self.pcm = np.frombuffer(self.parts['smpl'], '<i2')
        row = lambda name, kind: np.frombuffer(bytes(self.parts[name]), np.dtype(kind))
        bag, gen = [('gen', '<u2'), ('mod', '<u2')], [('what', '<u2'), ('low', 'u1'), ('high', 'u1')]
        self.presets = row('phdr', [('name', 'S20'), ('preset', '<u2'), ('bank', '<u2'), ('bag', '<u2'), ('rest', 'V12')])
        self.instruments = row('inst', [('name', 'S20'), ('bag', '<u2')])
        self.bags = {'p': row('pbag', bag), 'i': row('ibag', bag)}
        self.gens = {'p': row('pgen', gen), 'i': row('igen', gen)}
        self.samples = row('shdr', [('name', 'S20'), ('start', '<u4'), ('end', '<u4'), ('from', '<u4'), ('to', '<u4'), ('rate', '<u4'),
                                    ('key', 'u1'), ('cents', 'i1'), ('link', '<u2'), ('kind', '<u2')])

    def _chunks(self, raw, at, end):
        while at + 8 <= end:
            name = bytes(raw[at:at + 4]).decode('latin1')
            size = int(np.frombuffer(bytes(raw[at + 4:at + 8]), '<u4')[0])
            if name == 'LIST':
                self._chunks(raw, at + 12, at + 8 + size)
            else:
                self.parts[name] = raw[at + 8:at + 8 + size]
            at += 8 + size + size % 2

    def _zones(self, side, first, last):
        whole = {}
        for k in range(first, last):
            zone = dict(whole)
            for g in self.gens[side][self.bags[side][k]['gen']:self.bags[side][k + 1]['gen']]:
                what = int(g['what'])
                zone[what] = (int(g['low']), int(g['high'])) if what in (43, 44) else int(g['low']) + 256 * int(g['high'])
            if (41 if side == 'p' else 53) in zone:
                yield zone
            elif k == first:
                whole = zone

    @staticmethod
    def _signed(v):
        return v - 65536 if v > 32767 else v

    def note(self, preset, midi, velocity, length, release=0.15):
        """One note, stereo."""
        k = int(np.nonzero((self.presets['preset'] == preset) & (self.presets['bank'] == 0))[0][0])
        size = count(length + release)
        out = np.zeros((size, 2))
        key = int(round(midi))
        inside = lambda zone: all(zone.get(g, (0, 127))[0] <= v <= zone.get(g, (0, 127))[1] for g, v in ((43, key), (44, velocity)))
        for outer in self._zones('p', self.presets[k]['bag'], self.presets[k + 1]['bag']):
            if not inside(outer):
                continue
            which = outer[41]
            for zone in self._zones('i', self.instruments[which]['bag'], self.instruments[which + 1]['bag']):
                if not inside(zone):
                    continue
                it = self.samples[zone[53]]
                both = lambda g, d=0: self._signed(zone.get(g, d)) + self._signed(outer.get(g, 0))
                x = self.pcm[it['start']:it['end']].astype(float) / 32768
                a, b = int(it['from'] - it['start']), int(it['to'] - it['start'])
                root = zone.get(58, 255)
                root = int(it['key']) if root > 127 else root
                cents = both(52) + int(it['cents']) + 100 * both(51)
                ratio = 2 ** ((midi - root + cents / 100) / 12) * it['rate'] / SR
                at = np.arange(size) * ratio
                if zone.get(54, 0) & 1 and b > a + 8:
                    at = np.where(at < b, at, a + (at - a) % (b - a))
                    x = np.concatenate([x[:b], x[a:a + 40]])
                y = s.warp(x, at) * db(-0.04 * max(0, both(48)))
                attack = min(2 ** (self._signed(zone.get(34, 62536)) / 1200), 0.3)
                y = s.fade(y, max(attack, 0.001), 0)
                out += s.pan(y, np.clip(both(17) / 500, -1, 1)) * 0.5
        return s.fade(out, 0.001, release) * (velocity / 127)

    def play(self, preset, notes, n, seed, release=0.15):
        rng = np.random.default_rng(seed)
        out = np.zeros((n, 2))
        for t, length, midi, velocity, *_ in sorted(notes):
            lay(out, self.note(preset, midi, int(np.clip(velocity * 127, 1, 127)), length, release), count(t + rng.normal(0, 0.002)))
        return out
