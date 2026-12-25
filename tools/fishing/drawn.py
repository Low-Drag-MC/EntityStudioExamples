"""python drawn.py <folder> <fonts folder> [name...]: what is printed, written and painted, for Blender to bake into the models.

The fonts are free ones: IM Fell English, Homemade Apple, Unifraktur Cook. Pictures in grey are heights: black is deep, white is high.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import gaussian_filter

import motifs as m
from brush import Sheet, curve

FONTS = {'print': 'ofl_imfellenglish_IMFeENrm28P.ttf', 'slant': 'ofl_imfellenglish_IMFeENit28P.ttf', 'small': 'ofl_imfellenglishsc_IMFeENsc28P.ttf',
         'great': 'ofl_imfellgreatprimer_IMFeGPrm28P.ttf', 'black': 'ofl_unifrakturcook_UnifrakturCook-Bold.ttf', 'hand': 'apache_homemadeapple_HomemadeApple-Regular.ttf', 'han': 'LXGWWenKai-Medium.ttf'}
FOLDER = {'fonts': ''}


def font(kind, size):
    return ImageFont.truetype(os.path.join(FOLDER['fonts'], FONTS[kind]), size)


def cloud(w, h, size, seed):
    x = gaussian_filter(np.random.default_rng(seed).standard_normal((h, w)), size, mode='wrap')
    return x / x.std()


def picture(rows):
    return Image.fromarray((np.clip(rows, 0, 1) * 255 + 0.5).astype(np.uint8))


def aged(ink, paper, colour, seed, spots=0.5):
    """Ink (0 to 1) on old paper."""
    h, w = ink.shape
    tone = 1 + 0.030 * cloud(w, h, 60, seed) + 0.018 * cloud(w, h, 7, seed + 1) + 0.012 * cloud(w, h, 1, seed + 2)
    sheet = np.array(paper) * tone[..., None]
    stain = np.clip(cloud(w, h, 34, seed + 3) - 1.1, 0, 1)[..., None] * spots
    sheet = sheet * (1 - stain * np.array([0.10, 0.22, 0.38]))
    worn = np.clip(0.93 + 0.10 * cloud(w, h, 2, seed + 4), 0, 1)
    k = (np.clip(ink * worn, 0, 1))[..., None]
    return picture(sheet * (1 - k) + np.array(colour) * k)


def set_in(draw, text, kind, size, x, y, wide, lead, ink=255, justify=True):
    """Lines of a column, from y down. Returns where they end."""
    face = font(kind, size)
    line = []
    for word in text.split() + [None]:
        if word is None or draw.textlength(' '.join(line + [word]), font=face) > wide:
            if justify and word is not None and len(line) > 1:
                gap = (wide - sum(draw.textlength(w, font=face) for w in line)) / (len(line) - 1)
                at = x
                for w in line:
                    draw.text((at, y), w, font=face, fill=ink)
                    at += draw.textlength(w, font=face) + gap
            else:
                draw.text((x, y), ' '.join(line), font=face, fill=ink)
            y += lead
            line = []
        if word is not None:
            line.append(word)
    return y


NEWS = ('A small boat folded from this very page was seen on Tuesday to leave the kitchen sink and has not been heard of since. '
        'The owner, aged six, says that it had provisions for a week and a captain of good character. '
        'Harbour people advise that lost things are seldom lost for ever; most of them go somewhere, and it is damp there. '
        'Three thimbles, a glove, the key of the clock and one good umbrella are also reported missing from the same address. '
        'Whoever finds them is asked to treat them kindly, for they may have got used to swimming. '
        'The lighthouse keeper writes that the light has walked again and would the owner please come and fetch it. '
        'Weather: night, followed by more night. Wind from the neck, later from the cork. The moon rises when it is quiet. ')


def newsprint():
    w, h = 1536, 1024
    page = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(page)
    title = font('black', 150)
    d.text((w / 2, 88), 'The Evening Bottle', font=title, fill=255, anchor='mm')
    d.line((30, 170, w - 30, 170), fill=255, width=5)
    d.text((40, 176), 'No. 7,204', font=font('slant', 34), fill=235)
    d.text((w / 2, 178), 'LATE EDITION', font=font('small', 34), fill=235, anchor='ma')
    d.text((w - 40, 176), 'One Pearl', font=font('slant', 34), fill=235, anchor='ra')
    d.line((30, 220, w - 30, 220), fill=255, width=3)
    d.text((w / 2, 276), 'LOST AT SEA', font=font('great', 118), fill=255, anchor='mm')
    columns, gap = 5, 26
    wide = (w - 60 - gap * (columns - 1)) / columns
    words = NEWS.split()
    for i in range(columns):
        x = 30 + i * (wide + gap)
        y = 350
        text = ' '.join(words[(i * 37) % len(words):] + words)
        if i == 2:
            # a wood cut of what was lost
            d.rectangle((x, y, x + wide, y + 200), fill=70)
            for k in range(12):
                line = curve([(x + wide * t, y + 110 + 7 * k + 5 * math.sin(9 * t + k)) for t in np.linspace(0, 1, 9)], 5)
                d.line([tuple(p) for p in line], fill=230, width=2)
            for k in range(9):
                d.line((x, y + 8 + 10 * k, x + wide, y + 8 + 10 * k), fill=190 - 14 * k, width=2)
            cx = x + wide / 2
            d.polygon([(cx - 78, y + 96), (cx - 48, y + 136), (cx + 48, y + 136), (cx + 78, y + 96), (cx, y + 108)], fill=0, outline=255)
            d.polygon([(cx - 40, y + 100), (cx, y + 34), (cx + 40, y + 100)], fill=0, outline=255)
            d.line((cx, y + 34, cx, y + 100), fill=255, width=2)
            y += 212
        d.text((x + wide / 2, y + 16), ('A Boat Goes', 'The Clock Stops', 'No Trace', 'One Good Glove', 'Umbrella Weather')[i], font=font('slant', 38), fill=255, anchor='mm')
        y += 40
        face = font('print', 25)
        while y < h - 40:
            before = y
            y = set_in(d, ' '.join(text.split()[:int(wide * (h - 40 - y) / 27 / 12.5)] or ['.']), 'print', 25, x, y, wide, 27, 225)
            if y == before:
                break
        if i:
            d.line((x - gap / 2, 350, x - gap / 2, h - 30), fill=150, width=2)
    ink = np.asarray(page, np.float32) / 255
    return aged(gaussian_filter(ink, 0.6) * 0.92, (0.900, 0.855, 0.740), (0.115, 0.105, 0.110), 3)


LETTER = ('My dear friend, by the time this reaches you I shall have been at sea for quite a while. Do not worry. '
          'It is a small sea and somebody has put a cork in it. The stars are painted but they are painted well. '
          'I have a boat, a lamp and enough thread. At night something large goes by with a light upon its back and I wave to it. '
          'If you find this, please write back; put it in a bottle. Everything arrives in the end. With love, as ever. ')


def written():
    """Sheets of a letter, covered in writing from edge to edge."""
    w, h = 1024, 1024
    page = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(page)
    y, i = 14, 0
    words = (LETTER * 4).split()
    face = font('hand', 34)
    while y < h - 30:
        line = []
        while d.textlength(' '.join(line + [words[i % len(words)]]), font=face) < w - 70:
            line.append(words[i % len(words)])
            i += 1
        d.text((36 + 6 * math.sin(y), y), ' '.join(line), font=face, fill=240)
        y += 58
    ink = np.asarray(page, np.float32) / 255
    return aged(gaussian_filter(ink, 0.7), (0.930, 0.890, 0.790), (0.090, 0.105, 0.230), 11, 0.4)


def envelope():
    """The back of an envelope: a striped edge, folds that meet in the middle, a stamp, a postmark and to whom it goes. v runs from its front."""
    w, h = 1024, 1024
    paper = np.asarray(aged(np.zeros((h, w)), (0.890, 0.845, 0.735), (0, 0, 0), 21, 0.8), np.float32) / 255
    top = Image.fromarray((paper * 255).astype(np.uint8)).convert('RGB')
    big = top.resize((w * 2, h * 2), Image.LANCZOS)
    d = ImageDraw.Draw(big)
    edge = 74
    stripes = Image.new('RGB', big.size, (226, 214, 186))
    s = ImageDraw.Draw(stripes)
    for k in range(-30, 60):
        x = k * 156
        for shift, colour in ((0, (168, 44, 40)), (78, (44, 66, 122))):
            s.polygon([(x + shift, 0), (x + shift + 44, 0), (x + shift + 44 - 2048, 2048), (x + shift - 2048, 2048)], fill=colour)
    frame = Image.new('L', big.size, 255)
    ImageDraw.Draw(frame).rounded_rectangle((edge, edge, 2 * w - edge, 2 * h - edge), 30, fill=0)
    big.paste(stripes, (0, 0), frame)
    ink = Image.new('L', big.size, 0)
    e = ImageDraw.Draw(ink)
    for i, (text, x, y) in enumerate((('To whoever', 170, 1240), ('finds this,', 230, 1390), ('The Sea,', 190, 1590), ('Bottle', 330, 1740))):
        e.text((x, y), text, font=font('hand', 112), fill=235)
    # the postmark
    cx, cy = 1370, 1470
    for r in (210, 196, 132):
        e.ellipse((cx - r, cy - r, cx + r, cy + r), outline=200, width=8)
    e.text((cx, cy - 34), 'NECK', font=font('small', 78), fill=210, anchor='mm')
    e.text((cx, cy + 40), '25 XII', font=font('small', 74), fill=210, anchor='mm')
    for k in range(5):
        line = curve([(cx + 200 + 60 * t, cy - 120 + 58 * k + 16 * math.sin(t * 1.6)) for t in range(8)], 8)
        e.line([tuple(p) for p in line], fill=190, width=9)
    # the stamp under it
    x0, y0, x1, y1 = 1560, 1250, 1860, 1640
    d.rectangle((x0, y0, x1, y1), fill=(236, 226, 204))
    for k in range(13):
        for x, y in ((x0 + (x1 - x0) * k / 12, y0), (x0 + (x1 - x0) * k / 12, y1)):
            d.ellipse((x - 9, y - 9, x + 9, y + 9), fill=(150, 132, 100))
    for k in range(16):
        for x, y in ((x0, y0 + (y1 - y0) * k / 15), (x1, y0 + (y1 - y0) * k / 15)):
            d.ellipse((x - 9, y - 9, x + 9, y + 9), fill=(150, 132, 100))
    d.rectangle((x0 + 28, y0 + 28, x1 - 28, y1 - 28), fill=(32, 92, 96))
    d.polygon([(x0 + 118, y1 - 110), (x0 + 134, y0 + 130), (x1 - 134, y0 + 130), (x1 - 118, y1 - 110)], fill=(236, 226, 204))
    d.rectangle((x0 + 122, y0 + 200, x1 - 122, y0 + 240), fill=(176, 58, 46))
    d.polygon([(x0 + 126, y0 + 128), (x0 + 150, y0 + 84), (x1 - 126, y0 + 128)], fill=(176, 58, 46))
    d.polygon([(x0 + 28, y0 + 90), (x0 + 134, y0 + 112), (x0 + 28, y0 + 150)], fill=(240, 206, 120))
    d.polygon([(x1 - 28, y0 + 90), (x1 - 134, y0 + 112), (x1 - 28, y0 + 150)], fill=(240, 206, 120))
    d.rectangle((x0 + 28, y1 - 112, x1 - 28, y1 - 28), fill=(20, 58, 74))
    d.text(((x0 + x1) / 2, y1 - 68), '1 PEARL', font=font('small', 54), fill=(236, 226, 204), anchor='mm')
    a = np.asarray(big, np.float32) / 255
    k = np.asarray(ink, np.float32)[..., None] / 255 * 0.85
    a = a * (1 - k) + np.array([0.10, 0.11, 0.20]) * k
    a = a.reshape(h, 2, w, 2, 3).mean((1, 3))
    return picture(a * (1 + 0.02 * cloud(w, h, 3, 5)[..., None]))


WHITE = np.array([0.930, 0.945, 0.955])
PALE = np.array([0.215, 0.395, 0.770])
DEEP = np.array([0.018, 0.050, 0.270])


def cup():
    """Once round a cup, from its foot (up) to its rim (down); it was broken once, and mended with gold."""
    w, h = 1536, 512
    s = Sheet(w, h, 3, (True, False))
    m.bands(s, 0.05 * h, (0, 6, 0.9))
    m.leaves(s, 0.07 * h, 0.26 * h, 20, 4, False)
    m.scroll(s, 0.29 * h, 0.80 * h, 6, 6, 'peony', 0.30)
    m.bands(s, 0.84 * h, (0, 5, 0.9))
    m.fret(s, 0.86 * h, 0.955 * h, 40, 4)
    m.gilt(s, 0.985 * h, 0.035 * h)
    rng = np.random.default_rng(4)
    for start, to in (((410, 512), (560, 60)), ((505, 250), (690, 330)), ((690, 330), (760, 512))):
        points = [np.array(start) + (np.array(to) - np.array(start)) * t + rng.normal(0, 9, 2) * (0 < t < 1) for t in np.linspace(0, 1, 9)]
        s.stroke(points, 9, 8, 1.0, 'gold')
        s.stroke(points, 9, 8, 0.0, 'line')
    ink, gold = s.ink(1.0, 6), np.clip(s.layer('gold'), 0, 1)[..., None]
    pale, deep = np.clip(ink * 2, 0, 1)[..., None], np.clip(ink * 2 - 1, 0, 1)[..., None]
    c = WHITE * (1 + 0.012 * s.noise(60, 9)[..., None])
    c = c * (1 - pale) + PALE * pale
    c = c * (1 - deep) + DEEP * deep
    c = c * (1 - gold) + np.array([0.90, 0.64, 0.24]) * gold
    return picture(c)


def scales():
    """Heights of a fish's scales, that lie over each other towards v = 1; goes on at all sides."""
    n, across, down = 512, 6, 8
    v, u = np.mgrid[0:n, 0:n] / n
    best = np.zeros((n, n))
    for row in range(-2, down + 2):
        for shift in range(-1, across + 1):
            cx, cy = (shift + 0.5 * (row % 2) + 0.5) / across, (row + 0.35) / down
            dx, dy = (u - cx) * across, (v - cy) * down
            r = np.hypot(dx / 0.60, dy / 1.15)
            # each rises from under the ones before it to its own edge
            high = np.where((r < 1) & (dy > -1.2), 0.45 + 0.40 * np.clip(dy + 0.6, 0, 2) - 0.45 * r ** 6, 0)
            best = np.maximum(best, high)
    fine = 0.05 * np.cos(v * down * 2 * np.pi * 5)
    return picture(gaussian_filter(best + fine * (best > 0.1), 1.2, mode='wrap'))


def wound():
    """Heights of thread wound round and round: a thread is a sixteenth of the picture high."""
    n, count = 512, 16
    v, u = np.mgrid[0:n, 0:n] / n
    lean = v * count + 0.12 * np.sin(2 * np.pi * u)
    body = np.sqrt(np.clip(1 - (2 * (lean % 1) - 1) ** 2, 0, 1))
    twist = 0.5 + 0.5 * np.sin(2 * np.pi * (u * 40 + 3 * (lean % 1)))
    return picture(gaussian_filter(0.75 * body + 0.22 * twist * body, 0.8, mode='wrap'))


def dimples():
    n, across = 512, 8
    v, u = np.mgrid[0:n, 0:n] / n * across
    row = np.floor(v)
    dx, dy = (u + 0.5 * (row % 2)) % 1 - 0.5, v % 1 - 0.5
    return picture(1 - 0.85 * np.clip(1 - np.hypot(dx, dy) / 0.36, 0, 1) ** 0.6)


def tag():
    w, h = 512, 256
    page = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(page)
    d.rounded_rectangle((14, 14, w - 14, h - 14), 20, outline=170, width=5)
    d.text((w / 2 + 20, h / 2), 'No. 7', font=font('slant', 150), fill=240, anchor='mm')
    return aged(np.asarray(page, np.float32) / 255, (0.840, 0.745, 0.560), (0.20, 0.11, 0.08), 31)


def night():
    """Enamel of a night: deep blue with stars of gold leaf."""
    n = 1024
    rng = np.random.default_rng(8)
    big = Image.new('L', (n * 2, n * 2), 0)
    d = ImageDraw.Draw(big)
    placed = []
    while len(placed) < 95:
        x, y = rng.random(2) * n * 2
        r = float(rng.choice([9, 12, 16, 26, 40], p=[0.38, 0.26, 0.18, 0.12, 0.06]))
        if any(math.hypot(x - a, y - b) < r + c + 40 for a, b, c in placed):
            continue
        placed.append((x, y, r))
        points = 4 if r > 14 else 10
        turn = rng.random() * 6
        d.polygon([(x + (r if k % 2 == 0 else r * (0.26 if points == 4 else 0.75)) * math.cos(turn + math.pi * k / points),
                    y + (r if k % 2 == 0 else r * (0.26 if points == 4 else 0.75)) * math.sin(turn + math.pi * k / points)) for k in range(2 * points)], fill=255)
    gold = np.asarray(big, np.float32).reshape(n, 2, n, 2).mean((1, 3))[..., None] / 255
    tone = 1 + 0.10 * cloud(n, n, 70, 2) + 0.05 * cloud(n, n, 12, 3)
    c = np.array([0.075, 0.125, 0.330]) * tone[..., None]
    return picture(c * (1 - gold) + np.array([0.93, 0.76, 0.40]) * gold * (1 + 0.10 * cloud(n, n, 4, 5)[..., None]))


PLANKS = 8


def strake_heights():
    """A ship's side: planks along u that lie over each other towards v = 1, four blocks long and eight planks wide; goes on at all sides.
    Returns heights, and masks for the colour."""
    w, h = 2048, 1024
    v, u = np.mgrid[0:h, 0:w] / np.array([h, w]).reshape(2, 1, 1)
    row = np.floor(v * PLANKS).astype(int)
    down = v * PLANKS - row
    rng = np.random.default_rng(31)
    grain = cloud(w, h, (0.8, 26), 32) * 0.6 + cloud(w, h, (2.2, 90), 33) * 0.7
    high = 0.40 + 0.34 * down + 0.030 * grain
    joints = np.zeros((h, w))
    nails = np.zeros((h, w))
    tone = np.ones((h, w))
    for i in range(PLANKS):
        here = row == i
        cuts = sorted((0.13 + 0.37 * i + k * 0.5 + rng.uniform(-0.09, 0.09)) % 1 for k in range(2))
        shades = rng.uniform(0.80, 1.16, 2)
        lifts = rng.uniform(-0.05, 0.05, 2)
        first = ((u - cuts[0]) % 1) < ((cuts[1] - cuts[0]) % 1)
        tone = np.where(here, np.where(first, shades[0], shades[1]), tone)
        high = np.where(here, high + np.where(first, lifts[0], lifts[1]), high)
        for cut in cuts:
            far = np.abs((u - cut + 0.5) % 1 - 0.5) * w
            joints = np.where(here, np.maximum(joints, np.clip(1 - far / 3.5, 0, 1)), joints)
            for side in (-1, 1):
                for at in (0.28, 0.72):
                    nails += spot(w, h, cut * w + side * 17, (i + at) * h / PLANKS, 5.0)
        for k in range(16):
            nails += spot(w, h, (k + 0.5 + 0.12 * rng.standard_normal()) * w / 16, (i + 0.88) * h / PLANKS, 4.2)
    lap = np.clip(1 - down * 14, 0, 1)
    # cracks along the grain
    crack = np.clip(cloud(w, h, (0.7, 60), 35) - 2.3, 0, 1)
    high = high - 0.30 * joints - 0.30 * crack - 0.26 * lap + 0.10 * np.clip(nails, 0, 1)
    return high, dict(lap=lap, joints=joints, nails=np.clip(nails, 0, 1), crack=np.clip(crack * 2, 0, 1), tone=tone, grain=grain, down=down)


def spot(w, h, x, y, r):
    """A soft dot, that goes on at the other side."""
    out = np.zeros((h, w))
    reach = int(r * 3)
    ys, xs = np.mgrid[-reach:reach + 1, -reach:reach + 1]
    out[(int(y) + ys) % h, (int(x) + xs) % w] = np.clip(1.5 - np.hypot(xs, ys) / r, 0, 1)
    return out


def strakes_high():
    return picture(strake_heights()[0])


def strakes():
    """Its colours, to be laid over a paint: grey where nothing has happened to it."""
    high, m = strake_heights()
    h, w = high.shape
    base = 0.80 * m['tone'] * (1 + 0.075 * m['grain'])
    rgb = np.stack([base * 1.02, base, base * 0.96], axis=2)
    # bleached by the salt, green where it stays wet, brown below each nail
    salt = np.clip(cloud(w, h, (9, 60), 36) - 0.7, 0, 1.2)[..., None]
    rgb = rgb * (1 - 0.55 * salt) + np.array([1.05, 1.02, 0.94]) * 0.55 * salt
    moss = np.clip(0.55 * cloud(w, h, (16, 60), 37) + 0.40 * cloud(w, h, (3, 9), 39) + 0.25 * cloud(w, h, 1.2, 40) - 0.75 + 0.6 * m['lap'], 0, 1)[..., None]
    rgb = rgb * (1 - 0.6 * moss * np.array([1.0, 0.60, 0.80]))
    drip = np.zeros_like(high)
    for k in range(1, 46):
        drip = np.maximum(drip, np.roll(m['nails'], k, axis=0) * (1 - k / 46))
    drip = (gaussian_filter(drip, 1.4, mode='wrap') * np.clip(0.5 + 0.5 * cloud(w, h, 12, 38), 0, 1))[..., None]
    rgb = rgb * (1 - 0.75 * drip * np.array([0.35, 0.72, 0.95]))
    dark = np.clip(m['lap'] * 0.65 + m['joints'] * 0.8 + m['crack'] * 0.7 + m['nails'] * 0.6, 0, 0.92)[..., None]
    return picture(rgb * (1 - dark))


def canvas():
    """Old sailcloth: strips sewn together along v, patches, stains, darkness at the foot."""
    n = 1024
    v, u = np.mgrid[0:n, 0:n] / n
    base = np.ones((n, n)) * 0.86
    base += 0.018 * np.sin(u * n * math.pi / 2.0) + 0.018 * np.sin(v * n * math.pi / 2.0)
    base *= 1 + 0.05 * cloud(n, n, 50, 41) + 0.03 * cloud(n, n, (3, 30), 42)
    rgb = base[..., None] * np.array([1.0, 0.93, 0.78])
    page = Image.new('L', (n, n), 0)
    d = ImageDraw.Draw(page)
    rng = np.random.default_rng(43)
    for k in range(6):
        x = k * n / 6
        for off in (4, 22):
            for y in range(0, n, 18):
                d.line((x + off, y, x + off, y + 10), fill=200, width=2)
    seams = np.exp(-(((u * 6) % 1) * n / 6 - 13) ** 2 / 90)
    rgb *= (1 - 0.18 * seams)[..., None]
    for k in range(11):
        x, y = rng.uniform(0.05, 0.85, 2) * n
        a, b = rng.uniform(60, 150, 2)
        tone = np.array([(0.62, 0.20, 0.14), (0.80, 0.70, 0.52), (0.24, 0.36, 0.42), (0.78, 0.62, 0.34)][rng.integers(4)]) * rng.uniform(0.85, 1.1)
        turn = rng.uniform(-0.35, 0.35)
        corners = [(x + p * math.cos(turn) - q * math.sin(turn), y + p * math.sin(turn) + q * math.cos(turn)) for p, q in ((-a, -b), (a, -b * 0.9), (a * 0.94, b), (-a, b * 0.95))]
        mask = Image.new('L', (n, n), 0)
        ImageDraw.Draw(mask).polygon([(p / 1, q / 1) for p, q in corners], fill=255)
        k_ = (np.asarray(mask.filter(ImageFilter.GaussianBlur(0.8)), np.float32) / 255)[..., None]
        rgb = rgb * (1 - k_) + (base[..., None] * tone * 1.1) * k_
        inner = [(x + 0.90 * (p - x), y + 0.90 * (q - y)) for p, q in corners]
        for (x0, y0), (x1, y1) in zip(inner, inner[1:] + inner[:1]):
            long = math.hypot(x1 - x0, y1 - y0)
            for s in range(0, int(long), 20):
                t0, t1 = s / long, min(1, (s + 11) / long)
                d.line((x0 + (x1 - x0) * t0, y0 + (y1 - y0) * t0, x0 + (x1 - x0) * t1, y0 + (y1 - y0) * t1), fill=230, width=3)
    ink = (np.asarray(page, np.float32) / 255)[..., None]
    rgb = rgb * (1 - ink) + np.array([0.30, 0.22, 0.15]) * ink
    stain = np.clip(0.8 * cloud(n, n, 60, 44) + 0.5 * cloud(n, n, 9, 46) + 0.2 * cloud(n, n, 2, 47) - 0.6, 0, 1)[..., None]
    rgb *= 1 - stain * np.array([0.16, 0.22, 0.32])
    wet = np.clip((v - 0.55) * 1.6 + 0.16 * cloud(n, n, 40, 45) + 0.16 * cloud(n, n, 6, 48), 0, 1)[..., None]
    rgb *= 1 - wet * np.array([0.62, 0.42, 0.46])
    return picture(rgb)


def boards():
    """The names of ships that are no more: three boards, one over the other."""
    w, h = 1024, 768
    out = np.zeros((h, w, 3))
    names = (('PATIENCE', 'great', (0.055, 0.115, 0.10)), ('BONNE CHANCE', 'great', (0.10, 0.055, 0.050)), ('\u5317\u6597\u53f7', 'han', (0.05, 0.07, 0.13)))
    for i, (name, kind, ground) in enumerate(names):
        high = h // 3
        page = Image.new('L', (w, high), 0)
        d = ImageDraw.Draw(page)
        for inset, fat in ((16, 7), (30, 3)):
            d.rounded_rectangle((inset, inset, w - inset, high - inset), 26, outline=255, width=fat)
        size = 176
        while d.textlength(name, font=font(kind, size)) > w - 190:
            size -= 4
        d.text((w / 2, high / 2 - (0 if kind == 'han' else 4)), name, font=font(kind, size), fill=255, anchor='mm')
        for x in (66, w - 66):
            d.regular_polygon((x, high / 2, 20), 4, rotation=45, fill=255)
        ink = np.asarray(page, np.float32) / 255
        worn = np.clip(1.25 - np.clip(cloud(w, high, (5, 16), 50 + i) - 0.35, 0, 1.4) - 0.2 * np.abs(cloud(w, high, 2, 60 + i)), 0.10, 1)
        k = (ink * worn)[..., None]
        grain = 1 + 0.10 * cloud(w, high, (1, 30), 70 + i)
        wood = np.array(ground) ** (1 / 2.2) * grain[..., None]
        bare = np.clip(cloud(w, high, (4, 50), 80 + i) - 1.0, 0, 0.8)[..., None]
        wood = wood * (1 - bare) + np.array([0.52, 0.45, 0.36]) * grain[..., None] * bare
        out[i * high:(i + 1) * high] = wood * (1 - k) + np.array([0.93, 0.74, 0.38]) * (0.86 + 0.14 * grain[..., None]) * k
    return picture(out)


def framed(d, box, r, inset=(14, 26), fat=(6, 2)):
    x0, y0, x1, y1 = box
    for by, wide in zip(inset, fat):
        d.rounded_rectangle((x0 + by, y0 + by, x1 - by, y1 - by), r, outline=255, width=wide)


def lettered(w, h, ground, gold, write, seed, frame=True):
    """Gilt or painted letters on a painted board: write(draw) puts them down."""
    page = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(page)
    if frame:
        framed(d, (0, 0, w, h), 20)
    write(d)
    ink = np.asarray(page, np.float32) / 255
    worn = np.clip(1.30 - np.clip(cloud(w, h, (5, 16), seed) - 0.7, 0, 1.2) - 0.12 * np.abs(cloud(w, h, 2, seed + 1)), 0.2, 1)
    k = (ink * worn)[..., None]
    grain = 1 + 0.07 * cloud(w, h, (1, 30), seed + 2)
    wood = np.array(ground) * grain[..., None]
    bare = np.clip(cloud(w, h, (4, 50), seed + 3) - 1.5, 0, 0.7)[..., None]
    wood = wood * (1 - bare) + np.array([0.52, 0.45, 0.36]) * grain[..., None] * bare
    return wood * (1 - k) + np.array(gold) * (0.90 + 0.10 * grain[..., None]) * k


def signs():
    """What hangs about the pier: its name, the counter's board, two pages of the album, notes, the sky tonight, a life belt."""
    out = np.zeros((1024, 1024, 3))

    def name(d):
        d.text((330, 122), '\u74f6\u4e2d\u6d77', font=font('han', 168), fill=255, anchor='mm')
        d.line((612, 60, 612, 196), fill=255, width=3)
        d.text((800, 92), 'The Sea', font=font('great', 92), fill=255, anchor='mm')
        d.text((800, 172), 'in a Bottle', font=font('slant', 68), fill=255, anchor='mm')
    out[0:256] = lettered(1024, 256, (0.16, 0.30, 0.31), (0.95, 0.78, 0.42), name, 90)

    def counter(d):
        d.text((512, 74), 'TACKLE \u2022 WEIGHING \u2022 LAMP OIL', font=font('great', 58), fill=255, anchor='mm')
        d.text((512, 138), '\u6e14\u5177   \u79f0\u9c7c   \u706f\u6cb9', font=font('han', 50), fill=255, anchor='mm')
    out[256:448] = lettered(1024, 192, (0.90, 0.83, 0.66), (0.58, 0.13, 0.10), counter, 94)

    # the album, open
    pages = []
    for k, (fish, title, lines) in enumerate((('trout', 'Spoonbill Trout', ('Quick. Jumps at a flash', 'of silver; so would I.', 'Dessert spoon, Sheffield.')),
                                              ('eel', 'Key Eel', ('Lives in the wreck and', 'opens nothing any more.', 'Hold on, it is stronger', 'than it looks.')))):
        w, h = 320, 440
        page = Image.new('L', (w, h), 0)
        d = ImageDraw.Draw(page)
        d.text((w / 2, 40), title, font=font('slant', 34), fill=235, anchor='mm')
        d.line((60, 64, w - 60, 64), fill=120, width=2)
        for i, line in enumerate(lines):
            d.text((34, 262 + 36 * i), line, font=font('hand', 17), fill=225)
        d.text((w / 2, h - 24), str(6 + k), font=font('print', 20), fill=150, anchor='mm')
        sheet = np.asarray(aged(np.asarray(page, np.float32) / 255, (0.93, 0.87, 0.72), (0.20, 0.14, 0.12), 100 + 7 * k, 0.7), np.float32) / 255
        drawn = Image.open(os.path.join(FOLDER['out'], 'textures/gui/fish', fish + '.png')).convert('RGBA').resize((264, 132), Image.LANCZOS)
        a = np.asarray(drawn, np.float32) / 255
        at = sheet[90:222, 28:292]
        at[:] = at * (1 - a[..., 3:] * 0.92) + a[..., :3] * a[..., 3:] * 0.92
        shade = np.linspace(0, 1, w)[None, :, None]
        shade = shade if k == 1 else 1 - shade
        sheet *= 0.62 + 0.38 * np.clip(shade * 7, 0, 1) ** 0.6
        pages.append(sheet)
    out[448:888, 0:640] = np.concatenate(pages, 1)

    def note(box, write, paper, seed, colour=(0.16, 0.14, 0.20)):
        x0, y0, x1, y1 = box
        page = Image.new('L', (x1 - x0, y1 - y0), 0)
        write(ImageDraw.Draw(page))
        out[y0:y1, x0:x1] = np.asarray(aged(np.asarray(page, np.float32) / 255, paper, colour, seed, 0.9), np.float32) / 255

    def lost(d):
        d.text((96, 44), 'LOST', font=font('great', 56), fill=240, anchor='mm')
        for i, line in enumerate(('one sea.', 'Finder please', 'keep the cork', 'on.')):
            d.text((96, 100 + 40 * i), line, font=font('hand', 19), fill=230, anchor='mm')
        d.text((96, 264), '\u5bfb\u6d77\u542f\u4e8b', font=font('han', 30), fill=200, anchor='mm')

    def prices(d):
        d.text((96, 34), 'PEARLS', font=font('small', 34), fill=240, anchor='mm')
        for i, (what, much) in enumerate((('line', '8'), ('reel', '10'), ('lamp', '12'), ('advice', 'free'))):
            d.text((20, 74 + 40 * i), what, font=font('hand', 19), fill=230)
            d.text((172, 74 + 40 * i), much, font=font('hand', 19), fill=230, anchor='ra')
        d.text((96, 262), 'no credit', font=font('slant', 26), fill=200, anchor='mm')
    note((640, 448, 832, 736), lost, (0.90, 0.84, 0.70), 120)
    note((832, 448, 1024, 736), prices, (0.80, 0.86, 0.84), 127)
    night_ = Image.open(os.path.join(FOLDER['out'], 'textures/sea/sky_night.png')).convert('RGB')
    w, h = night_.size
    tonight = night_.crop((int(w * 0.13), int(h * 0.12), int(w * 0.13) + int(h * 0.80 * 384 / 288), int(h * 0.92))).resize((384, 288), Image.LANCZOS)
    chart = np.clip(np.asarray(tonight, np.float32) / 255 * 2.1, 0, 1) ** 0.8
    mask = Image.new('L', (384, 288), 0)
    d = ImageDraw.Draw(mask)
    d.rectangle((8, 8, 375, 279), outline=255, width=3)
    d.text((192, 262), 'the sky, tonight and every night', font=font('slant', 22), fill=255, anchor='mm')
    k = (np.asarray(mask, np.float32) / 255)[..., None]
    out[736:1024, 640:1024] = chart * (1 - k) + np.array([0.93, 0.84, 0.60]) * k

    def belt(d):
        d.text((320, 66), 'THE BOTTLENECK \u2022 \u74f6\u9888\u53f7 \u2022', font=font('han', 45), fill=255, anchor='mm')
    out[888:1024, 0:640] = lettered(640, 136, (0.93, 0.90, 0.82), (0.12, 0.17, 0.26), belt, 98, frame=False)
    return picture(out)


def dial():
    """The face of a watch, its figures and dots."""
    n = 512
    page = Image.new('L', (n, n), 0)
    d = ImageDraw.Draw(page)
    c = n / 2
    for k in range(60):
        a = math.tau * k / 60
        r0, wide = (0.86, 5) if k % 5 == 0 else (0.90, 2)
        d.line((c + 0.95 * c * math.sin(a), c - 0.95 * c * math.cos(a), c + r0 * c * math.sin(a), c - r0 * c * math.cos(a)), fill=255, width=wide)
    for k, figure in enumerate(('XII', 'I', 'II', 'III', 'IIII', 'V', 'VI', 'VII', 'VIII', 'IX', 'X', 'XI')):
        a = math.tau * k / 12
        d.text((c + 0.70 * c * math.sin(a), c - 0.70 * c * math.cos(a)), figure, font=font('great', 62), fill=255, anchor='mm')
    d.text((c, c * 0.66), 'Slow', font=font('slant', 34), fill=210, anchor='mm')
    d.ellipse((c - 58, c * 1.28 - 58 + 30, c + 58, c * 1.28 + 58 + 30), outline=200, width=3)
    for k in range(12):
        a = math.tau * k / 12
        d.line((c + 54 * math.sin(a), c * 1.28 + 30 - 54 * math.cos(a), c + 46 * math.sin(a), c * 1.28 + 30 - 46 * math.cos(a)), fill=200, width=2)
    return aged(np.asarray(page, np.float32) / 255, (0.90, 0.92, 0.80), (0.08, 0.10, 0.14), 170, 0.8)


def corky():
    """Cork, that goes on at all sides: grains pressed together, and holes."""
    n = 512
    rng = np.random.default_rng(180)
    count = 900
    at = rng.uniform(0, n, (count, 2))
    y, x = np.mgrid[0:n, 0:n]
    from scipy.spatial import cKDTree
    tree = cKDTree(at, boxsize=n)
    warp = lambda s: 4.0 * cloud(n, n, 9, s)
    far, who = tree.query(np.stack([(y + warp(181)) % n, (x + warp(182)) % n], -1).reshape(-1, 2), k=2)
    edge = np.clip((far[:, 1] - far[:, 0]).reshape(n, n) / 3.0, 0, 1)
    tone = rng.uniform(0.74, 1.12, count)[who[:, 0]].reshape(n, n)
    red = rng.uniform(-0.04, 0.05, count)[who[:, 0]].reshape(n, n)
    holes = np.clip(cloud(n, n, (3.0, 6.0), 183) - 1.7, 0, 1)
    dark = np.clip(np.where(rng.random(count)[who[:, 0]].reshape(n, n) > 0.93, 0.5, 0) + holes * 1.4, 0, 0.9)
    base = tone * (0.80 + 0.20 * edge) * (1 + 0.05 * cloud(n, n, 1.2, 184)) * (1 - dark)
    CORKY['high'] = 0.6 + 0.25 * edge - 0.6 * dark + 0.03 * cloud(n, n, 1, 185)
    return picture(np.stack([base * (0.80 + red), base * 0.62, base * (0.42 - red)], 2))


CORKY = {}


def corky_normal():
    corky()
    return leans(CORKY['high'], 1.6)


def nut():
    """The boat's name, for her stern and her bows."""
    def name(d):
        d.text((256, 70), 'NUTSHELL', font=font('great', 74), fill=255, anchor='mm')
        d.text((256, 128), '\u80e1\u6843\u53f7', font=font('han', 42), fill=255, anchor='mm')
    return picture(lettered(512, 160, (0.55, 0.16, 0.12), (0.95, 0.84, 0.58), name, 104, frame=False))


def plank():
    """Weathered boards that go on at all sides: the grain along v; six boards beside each other, two blocks wide and long."""
    n = 1024
    v, u = np.mgrid[0:n, 0:n] / n
    rng = np.random.default_rng(140)
    count = 6
    row = np.floor(u * count).astype(int)
    tone = rng.uniform(0.80, 1.14, count)[row]
    warm = rng.uniform(-0.05, 0.05, count)[row]
    grain = np.zeros((n, n))
    for k in range(count):
        g = cloud(n, n, (40, 1.1), 141 + k) * 0.6 + cloud(n, n, (120, 4.0), 151 + k) * 0.7
        grain = np.where(row == k, g, grain)
    far = np.minimum((u * count) % 1, 1 - (u * count) % 1) * n / count
    gap = np.clip(1 - far / 3.2, 0, 1)
    ends = np.zeros((n, n))
    for k in range(count):
        cut = (0.17 + 0.41 * k) % 1
        ends = np.where(row == k, np.clip(1 - np.abs((v - cut + 0.5) % 1 - 0.5) * n / 2.6, 0, 1), ends)
    crack = np.clip(cloud(n, n, (60, 0.8), 160) - 2.2, 0, 1)
    dark = np.clip(np.maximum(gap, ends) + crack * 1.2, 0, 1)
    base = 0.50 * tone * (1 + 0.16 * grain)
    grey = np.clip(cloud(n, n, (90, 40), 161) * 0.14 + 0.50, 0, 0.9)[..., None]
    rgb = np.stack([base * (1.22 + warm), base * 0.98, base * (0.72 - warm)], 2) * (1 - grey) + np.stack([base * 1.06, base * 1.04, base * 0.98], 2) * grey
    PLANK['high'] = 0.55 + 0.10 * grain + 0.10 * (tone - 1) - 0.5 * dark
    return picture(rgb * (1 - 0.85 * dark)[..., None])


PLANK = {}


def leans(high, strong):
    """A normal's x and y out of heights, for a picture that goes on."""
    dx = (np.roll(high, -1, 1) - np.roll(high, 1, 1)) * strong
    dy = (np.roll(high, -1, 0) - np.roll(high, 1, 0)) * strong
    long = np.sqrt(1 + dx * dx + dy * dy)
    return picture(np.stack([0.5 - 0.5 * dx / long, 0.5 + 0.5 * dy / long, np.zeros_like(high)], 2))


def plank_normal():
    plank()
    return leans(PLANK['high'], 3.2)


def strakes_normal():
    return leans(strake_heights()[0], 4.5)


DRAWINGS = {'plaque': lambda: signs().crop((0, 0, 1024, 256)), 'flat': lambda: Image.new('RGB', (4, 4), (128, 128, 0)), 'white': lambda: Image.new('RGB', (4, 4), (255, 255, 255)),
            'newsprint': newsprint, 'written': written, 'envelope': envelope, 'cup': cup, 'scales': scales, 'wound': wound, 'dimples': dimples, 'tag': tag, 'night': night,
            'strakes': strakes, 'strakes_high': strakes_high, 'canvas': canvas, 'boards': boards, 'signs': signs, 'nut': nut, 'dial': dial, 'corky': corky, 'corky_normal': corky_normal, 'plank': plank, 'plank_normal': plank_normal, 'strakes_normal': strakes_normal}

if __name__ == '__main__':
    os.makedirs(sys.argv[1], exist_ok=True)
    FOLDER['fonts'] = os.path.abspath(sys.argv[2])
    FOLDER['out'] = os.path.abspath(os.path.join(sys.argv[1], 'out'))
    for name in sys.argv[3:] or DRAWINGS:
        DRAWINGS[name]().save(f'{sys.argv[1]}/{name}.png')
        print('drawn', name)
