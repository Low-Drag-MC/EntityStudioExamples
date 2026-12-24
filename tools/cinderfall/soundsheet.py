"""Pictures of sounds side by side, for whoever cannot listen: the wave over a spectrogram, 40 Hz at its foot and 16 kHz
at its top, all on one scale of seconds, and the numbers of each. Used by build_sounds.py."""

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

import soundlab as lab

LOW, HIGH = 40.0, 16000.0
MARKS = (100, 1000, 10000)


def numbers(sound):
    envelope = ndimage.uniform_filter1d(np.abs(sound), lab.samples(0.005))
    top = int(np.argmax(envelope))
    quiet = np.nonzero(envelope[:top + 1] < envelope[top] * 0.1)[0]
    spectrum = np.abs(np.fft.rfft(sound)) ** 2
    frequencies = np.fft.rfftfreq(len(sound), 1 / lab.RATE)
    whole = spectrum.sum() + 1e-12
    bands = [100 * spectrum[(frequencies >= a) & (frequencies < b)].sum() / whole
             for a, b in ((0, 80), (80, 250), (250, 1000), (1000, 4000), (4000, 22050))]
    return dict(seconds=len(sound) / lab.RATE, loud=lab.loudness(sound), peak=lab.to_db(np.max(np.abs(sound))),
                loudest=top / lab.RATE, attack=(top - (quiet[-1] if len(quiet) else 0)) / lab.RATE,
                first=abs(float(sound[0])), last=abs(float(sound[-1])),
                centre=float((frequencies * spectrum).sum() / whole), bands=bands)


def spectrogram(sound, width, height):
    size = 2048
    hop = max(1, len(sound) // width)
    padded = np.pad(sound, (size // 2, size))
    window = np.hanning(size)
    columns = [np.abs(np.fft.rfft(padded[i * hop:i * hop + size] * window)) for i in range(width)
               if i * hop + size <= len(padded)]
    image = 20 * np.log10(np.array(columns).T / (size / 4) + 1e-7)
    rows = np.exp(np.linspace(np.log(HIGH), np.log(LOW), height)) / (lab.RATE / size)
    picked = ndimage.map_coordinates(image, np.meshgrid(rows, np.arange(image.shape[1]), indexing='ij'), order=1)
    shade = np.clip((picked + 90) / 80, 0, 1)
    return np.stack([np.clip(shade * 2.2 - 0.2, 0, 1), np.clip(shade * 2.0 - 0.9, 0, 1),
                     np.clip(np.where(shade < 0.4, shade * 1.6, 1.0 - shade), 0, 1)], -1)


def sheet(sounds, path, columns=4, a_second=170, height=130, longest=4.0):
    """sounds: [(label, samples)...]"""
    wave = 34
    longest = min(longest, max(len(s) for _, s in sounds) / lab.RATE)
    cell = (int(longest * a_second) + 8, height + wave + 30)
    rows = (len(sounds) + columns - 1) // columns
    page = Image.new('RGB', (cell[0] * columns, cell[1] * rows), (24, 24, 28))
    draw = ImageDraw.Draw(page)
    for i, (label, sound) in enumerate(sounds):
        x, y = (i % columns) * cell[0], (i // columns) * cell[1]
        shown = sound[:lab.samples(longest)]
        width = max(2, int(len(shown) / lab.RATE * a_second))
        n = numbers(sound)
        draw.text((x + 2, y + 1), label, fill=(255, 230, 160))
        draw.text((x + 2, y + 13), f'{n["seconds"]:.2f}s L{n["loud"]:.0f} pk{n["peak"]:.1f} at{n["loudest"]:.2f} '
                                   f'{n["centre"]:.0f}Hz', fill=(170, 170, 180))
        for c in range(width):
            part = np.abs(shown[c * len(shown) // width:(c + 1) * len(shown) // width + 1])
            h = int(np.max(part) * (wave / 2 - 1)) if len(part) else 0
            draw.line((x + c, y + 28 + wave // 2 - h, x + c, y + 28 + wave // 2 + h), fill=(120, 190, 230))
        picture = (spectrogram(shown, width, height) * 255).astype(np.uint8)
        page.paste(Image.fromarray(picture), (x, y + 28 + wave))
        for mark in MARKS:
            at = y + 28 + wave + int(height * np.log(HIGH / mark) / np.log(HIGH / LOW))
            draw.line((x, at, x + 5, at), fill=(255, 255, 255))
        for tick in range(1, int(longest * 4) + 1):
            draw.line((x + tick * a_second // 4, y + 26, x + tick * a_second // 4, y + 28 + (2 if tick % 4 else 6)),
                      fill=(255, 255, 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    page.save(path)
