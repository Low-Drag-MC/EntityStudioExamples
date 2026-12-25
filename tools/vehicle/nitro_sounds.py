"""Makes the sounds of the car's nitro and of its body against a wall, out of shaped noise and struck-metal tones: made
rather than recorded, so nobody's recording is in the mod. Nothing is random but by a seed, so building again gives the
same files.

    python tools/vehicle/nitro_sounds.py
"""

import subprocess
from pathlib import Path

import numpy as np

RATE = 44100
OUT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/es_examples_vehicle/sounds'


def times(length):
    return np.arange(int(round(length * RATE))) / RATE


def shaped(rng, count, gain):
    """Noise whose spectrum is `gain` of the frequency. Made of whole turns, so it runs on into its own start."""
    freqs = np.fft.rfftfreq(count, 1 / RATE)
    spectrum = gain(freqs) * np.exp(2j * np.pi * rng.random(len(freqs)))
    spectrum[0] = 0
    sound = np.fft.irfft(spectrum, count)
    return sound / np.sqrt(np.mean(sound ** 2))


def band(low, high, slope=2):
    return lambda f: 1 / (1 + (low / np.maximum(f, 1)) ** (2 * slope)) / (1 + (f / high) ** (2 * slope))


def peaks(centres, sharpness):
    def gain(f):
        return sum(g / np.sqrt(1 + (sharpness * (f / c - c / np.maximum(f, 1))) ** 2) for c, g in centres)
    return gain


def wander(rng, count, slowest, fastest):
    """A slow random level about 0, from -1 to 1 or so; it joins on to its start as well."""
    return shaped(rng, count, band(slowest, fastest, 3)) * 0.5


def swept(rng, t, start, end, seconds, width=0.9):
    """Noise through a band that falls from `start` to `end` Hz: bands of it laid over each other, each in its time."""
    out = np.zeros(len(t))
    at = end + (start - end) * np.exp(-t / seconds)
    for centre in np.geomspace(min(start, end) * 0.7, max(start, end) * 1.4, 14):
        near = np.exp(-(np.log(at / centre) / (0.35 * width)) ** 2)
        out += near * shaped(rng, len(t), band(centre * 0.75, centre * 1.35, 2))
    return out / 2


def thump(t, start, end, seconds, fall):
    phase = 2 * np.pi * np.cumsum(end + (start - end) * np.exp(-t / fall)) / RATE
    return np.sin(phase) * np.exp(-t / seconds)


def ring(rng, t, partials, seconds):
    out = np.zeros(len(t))
    for freq, level in partials:
        out += level * np.sin(2 * np.pi * freq * (1 + 0.004 * rng.random()) * t + 6.28 * rng.random()) * np.exp(
            -t / (seconds * (0.5 + rng.random()) * (800 / freq) ** 0.4))
    return out


def struck(count, at, sound):
    """`sound` from second `at` on, in `count` samples of silence."""
    out = np.zeros(count)
    start = int(at * RATE)
    part = sound[:max(0, count - start)]
    out[start:start + len(part)] = part
    return out


def fades(sound, end=0.05):
    tail = int(end * RATE)
    sound = sound.copy()
    sound[-tail:] *= np.linspace(1, 0, tail) ** 2
    sound[:32] *= np.linspace(0, 1, 32)
    return sound


def write(name, sound, loudness, drive=1.2):
    """Brought to one loudness, its peaks bent over rather than cut."""
    sound = sound - np.mean(sound)
    loud = np.sqrt(np.mean(sorted_loudest(sound) ** 2))
    sound = np.tanh(sound / loud * loudness * drive) / drive
    sound *= min(1.0, 0.95 / np.max(np.abs(sound)))
    path = OUT / f'{name}.ogg'
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ['ffmpeg', '-y', '-v', 'error', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1',
         '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '5', str(path)],
        input=sound.astype(np.float32).tobytes(), check=True)
    print(f'{path.name:18} {len(sound) / RATE:.2f} s, peak {np.max(np.abs(sound)):.2f}, '
          f'rms {np.sqrt(np.mean(sound ** 2)):.3f}')


def sorted_loudest(sound, part=0.25):
    """The loudest quarter of it by tenths of a second: what a sound with a long tail is heard as."""
    size = min(len(sound), RATE // 10)
    blocks = sound[:len(sound) // size * size].reshape(-1, size)
    order = np.argsort(-np.mean(blocks ** 2, axis=1))
    return blocks[order[:max(1, int(len(blocks) * part))]].ravel()


def nitro_burn():
    """A jet held open: a rough low roar, the gas rushing over it, and a thin whistle of the nozzle."""
    rng = np.random.default_rng(11)
    count = int(3 * RATE)
    t = np.arange(count) / RATE
    roar = shaped(rng, count, peaks([(62, 1.0), (118, 1.1), (205, 0.8), (390, 0.5)], 2.2))
    roar *= 1 + 0.5 * np.clip(shaped(rng, count, band(18, 46, 3)), -1.6, 1.6)
    rush = shaped(rng, count, band(500, 2600, 1)) * (1 + 0.22 * wander(rng, count, 3, 14))
    hiss = shaped(rng, count, band(4200, 9500, 2)) * (1 + 0.3 * wander(rng, count, 6, 30))
    whistle = shaped(rng, count, peaks([(1180, 1.0), (1765, 0.5)], 40)) * (1 + 0.4 * wander(rng, count, 1, 5))
    beat = 1 + 0.12 * np.sin(2 * np.pi * 34 * t)
    write('nitro_burn', (roar * beat + 0.62 * rush + 0.2 * hiss + 0.1 * whistle), 0.30)


def nitro_light():
    """The gas let in, and the whole of it going up."""
    rng = np.random.default_rng(12)
    t = times(1.25)
    count = len(t)
    catches = 0.055
    late = np.clip(t - catches, 0, None)
    gone = (t > catches).astype(float)
    puff = shaped(rng, count, band(2500, 9000, 2)) * np.exp(-((t - 0.03) / 0.02) ** 2)
    boom = 2.4 * thump(late, 150, 44, 0.20, 0.05) * gone
    crack = 1.5 * shaped(rng, count, band(300, 5000, 1)) * np.exp(-late / 0.030) * gone
    rises = 1 - np.exp(-late / 0.02)
    whoosh = swept(rng, late, 4200, 620, 0.16) * rises * np.exp(-late / 0.34) * gone
    roar = shaped(rng, count, peaks([(70, 1), (130, 1), (240, 0.7)], 2)) * rises * np.exp(-late / 0.42) * gone
    write('nitro_light', fades(0.5 * puff + boom + crack + 1.25 * whoosh + 0.9 * roar, 0.3), 0.42, 1.6)


def nitro_out():
    """The gas shut off, and what is left of it going off in the pipes."""
    rng = np.random.default_rng(13)
    t = times(0.95)
    count = len(t)
    sigh = swept(rng, t, 2600, 260, 0.12) * np.exp(-t / 0.13)
    out = 0.9 * sigh
    for at, level, pitch in [(0.12, 1.0, 1.0), (0.235, 0.65, 1.18), (0.30, 0.45, 0.9), (0.47, 0.28, 1.3)]:
        length = times(0.16)
        pop = 1.6 * thump(length, 210 * pitch, 80 * pitch, 0.035, 0.012)
        pop += 1.3 * shaped(rng, len(length), band(350 * pitch, 3600, 1)) * np.exp(-length / 0.014)
        pop += 0.5 * shaped(rng, len(length), peaks([(300 * pitch, 1), (610 * pitch, 0.6)], 6)) * np.exp(-length / 0.05)
        out += struck(count, at, level * pop)
    write('nitro_out', fades(out, 0.2), 0.36, 1.5)


METAL = [(411, 0.5), (667, 0.8), (1043, 1.0), (1391, 0.8), (1874, 0.9), (2450, 0.7), (3120, 0.6), (4210, 0.45),
         (5380, 0.3)]


def body_scrape():
    """Sheet metal dragged over stone: grit catching at it, and the panel singing along."""
    rng = np.random.default_rng(14)
    count = int(2.4 * RATE)
    grit = np.clip(np.abs(shaped(rng, count, band(9, 60, 2))), 0, 2.4)
    catches = np.clip(np.abs(shaped(rng, count, band(2, 9, 2))), 0, 2)
    panel = shaped(rng, count, peaks(METAL, 26)) * (0.35 + 0.65 * grit)
    stone = shaped(rng, count, band(900, 6500, 1)) * (0.25 + 0.75 * grit)
    under = shaped(rng, count, band(90, 340, 2)) * (0.5 + 0.5 * catches)
    write('body_scrape', (0.9 * panel + 0.75 * stone + 0.4 * under) * (0.65 + 0.35 * catches), 0.24)


def body_crash(name, seed):
    """The body stove in: a thud, sheet metal giving way in a few goes, and bits coming down after."""
    rng = np.random.default_rng(seed)
    t = times(1.1)
    count = len(t)
    out = 2.6 * thump(t, 128, 46, 0.13, 0.03)
    out += 1.2 * shaped(rng, count, band(140, 1200, 1)) * np.exp(-t / 0.06)
    at = 0.0
    level = 1.0
    for _ in range(6):
        length = times(0.4)
        bent = [(f * (0.8 + 0.5 * rng.random()), g) for f, g in METAL]
        crunch = 0.35 * ring(rng, length, bent, 0.09)
        crunch += 1.1 * shaped(rng, len(length), band(700, 5200, 1)) * np.exp(-length / 0.028)
        out += struck(count, at, level * crunch)
        at += 0.018 + 0.05 * rng.random()
        level *= 0.74
    for _ in range(9):
        length = times(0.12)
        bit = ring(rng, length, [(2600 + 4200 * rng.random(), 1), (3900 + 5200 * rng.random(), 0.6)], 0.03)
        out += struck(count, 0.22 + 0.6 * rng.random() ** 1.3, 0.10 * bit)
    write(name, fades(out, 0.3), 0.44, 1.7)


if __name__ == '__main__':
    nitro_burn()
    nitro_light()
    nitro_out()
    body_scrape()
    for number, seed in enumerate((21, 22, 23), 1):
        body_crash(f'body_crash_{number}', seed)
