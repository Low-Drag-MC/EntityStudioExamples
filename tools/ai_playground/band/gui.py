"""python gui.py <figures folder> <fonts folder> <assets folder>: the interface's small pictures, in the inks of the posters."""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter

from pictures import MORE, Sheet, circle, curve, line, star

FIGURES, FONTS, ASSETS = sys.argv[1:4]
OUT = f'{ASSETS}/textures/gui'
os.makedirs(OUT, exist_ok=True)


def rgb(text):
    return tuple(int(text[i:i + 2], 16) / 255 for i in (0, 2, 4))


CREAM, INK, GOLD, ORANGE = rgb('F6E8C3'), rgb('14121A'), rgb('FFC43D'), rgb('F0812B')
RED, GREEN, LIME, TEAL = rgb('D63B2C'), rgb('3E9B4F'), rgb('9FD356'), rgb('1F6F5C')


def oval(s, x, y, rx, ry, turn=0.0):
    c, d = np.cos(turn), np.sin(turn)
    u, v = (s.x - x) * c + (s.y - y) * d, -(s.x - x) * d + (s.y - y) * c
    k = np.hypot(u / rx, v / ry)
    return (k - 1) * min(rx, ry)


def dots(s, much, cell=4.2):
    """A printer's dots, below 0 where there is ink: the more the higher {much} is."""
    u, v = s.x * 0.91 + s.y * 0.41, -s.x * 0.41 + s.y * 0.91
    screen = 0.5 + 0.25 * (np.cos(2 * np.pi * u / cell) + np.cos(2 * np.pi * v / cell))
    return (screen - much) * cell * 0.4


def within(a, *others):
    for other in others:
        a = np.maximum(a, other)
    return a


# ---- stars

s = Sheet(64, 64)
s.lay(star(s, 32, 33.5, 30.5, 0.56) - 1.0, INK)
s.lay(star(s, 32, 33.5, 25.5, 0.56), GOLD)
s.lay(within(star(s, 32, 33.5, 25.5, 0.56), dots(s, (s.y - 26) / 36)), ORANGE)
s.lay(within(star(s, 30.6, 32, 20.5, 0.52), 23 - (32 - s.x) - (33 - s.y)), CREAM, 0.85)
s.keep(f'{OUT}/star.png')
s = Sheet(64, 64)
s.lay(star(s, 32, 33.5, 30.5, 0.56) - 1.0, INK, 0.55)
s.lay(star(s, 32, 33.5, 25.5, 0.56), rgb('4A4250'), 0.80)
s.keep(f'{OUT}/star_empty.png')

# ---- a leaf of a water lily, for how many times a note counts

s = Sheet(128, 128)
a = np.arctan2(s.y - 64, s.x - 64)
notch = np.abs((a + 2.1 + np.pi) % (2 * np.pi) - np.pi) - 0.16
pad = circle(s, 64, 64, 58 + 1.4 * np.sin(5 * a))
hole = -np.maximum(notch * np.maximum(np.hypot(s.x - 64, s.y - 64), 4), 10 - np.hypot(s.x - 64, s.y - 64))
s.lay(within(pad - 4, hole), INK)
s.lay(within(pad, hole + 3), GREEN)
s.lay(within(pad, hole + 3, dots(s, np.hypot(s.x - 52, s.y - 48) / 88 - 0.10, 5)), rgb('1D5B3E'))
for i in range(9):
    t = -2.1 + 2 * np.pi * (i + 0.5) / 9
    s.lay(within(line(s, [(64 + 8 * np.cos(t), 64 + 8 * np.sin(t)), (64 + 50 * np.cos(t), 64 + 50 * np.sin(t))], 1.8), hole + 3), LIME, 0.7)
s.keep(f'{OUT}/leaf.png')

# ---- how the crowd feels: one of the shrooms, from furious to beside itself

for number, (cap, brow, eye, mouth, cheeks) in enumerate((
        (rgb('A3201C'), 5, 0.62, -9, 0), (rgb('C9402C'), 2.0, 0.85, -3, 0), (RED, -1, 1.0, 6, 0.5), (rgb('EE4B34'), -4, 1.2, 11, 1.0))):
    s = Sheet(96, 96)
    top = within(oval(s, 48, 42, 43, 35), s.y - 46)
    face = oval(s, 48, 60, 27, 27)
    both = np.minimum(top, face)
    s.lay(both - 3.6, INK)
    s.lay(face, CREAM)
    s.lay(within(face, dots(s, (s.x - 34) / 70)), rgb('E0BE8C'))
    for side in (-1, 1):
        x = 48 + side * 11
        s.lay(circle(s, x, 61, 6.0 * eye), INK)
        s.lay(circle(s, x - 1.8, 61 - 2.0 * eye, 1.9 * eye), CREAM)
        s.lay(line(s, [(x - side * 6, 53 - 4 * (eye - 1) + brow * 0.9), (x + side * 6, 53 - 4 * (eye - 1) - brow * 0.6)], 3.0), INK)
        if cheeks:
            s.lay(oval(s, 48 + side * 19, 69, 4.6, 3.2), rgb('F08A6A'), cheeks)
    if mouth > 8:
        s.lay(within(oval(s, 48, 72, 10, 10), 71 - s.y), INK)
        s.lay(within(oval(s, 48, 80, 6, 4.5), oval(s, 48, 72, 9, 9)), RED)
    else:
        s.lay(line(s, curve([(39, 75 - mouth * 0.5), (48, 75 + mouth * 0.5), (57, 75 - mouth * 0.5)], 8), 3.2), INK)
    s.lay(top - 1.2, INK)
    s.lay(top, cap)
    s.lay(within(top, dots(s, (s.y - 22) / 44)), tuple(0.62 * c for c in cap))
    for x, y, r in ((30, 24, 7), (53, 17, 6), (70, 31, 7.5), (45, 35, 5), (19, 38, 5)):
        s.lay(within(circle(s, x, y, r), top + 1.5), CREAM)
    s.keep(f'{OUT}/mood{number}.png')

# ---- the snail that goes along the song

s = Sheet(64, 48)
body = np.minimum(oval(s, 30, 40, 26, 5.5), oval(s, 50, 31, 7, 11, -0.2))
stalks = np.minimum(line(s, [(50, 22), (48, 10)], 3.4), line(s, [(54, 22), (58, 11)], 3.4))
eyes = np.minimum(circle(s, 48, 9, 4.2), circle(s, 58.5, 10, 4.2))
shell = circle(s, 26, 24, 17)
s.lay(np.minimum(np.minimum(body, shell), np.minimum(stalks, eyes)) - 2.4, INK)
s.lay(np.minimum(body, stalks), rgb('E2A65C'))
s.lay(eyes, CREAM)
s.lay(np.minimum(circle(s, 49.3, 9, 1.9), circle(s, 59.8, 10, 1.9)), INK)
s.lay(shell, ORANGE)
s.lay(within(shell, dots(s, (s.y - 10) / 34)), RED)
turns = [(26 + (15.5 - 13 * t) * np.cos(6.2832 * 2.0 * t + 0.9), 24 + (15.5 - 13 * t) * np.sin(6.2832 * 2.0 * t + 0.9)) for t in np.linspace(0, 1, 44)]
s.lay(line(s, turns, 2.6), INK)
s.keep(f'{OUT}/snail.png')

# ---- a pin for the posters, a dot for a note of the row, and what grows at the picture's edge

s = Sheet(32, 32)
s.lay(circle(s, 17.5, 19, 9), INK, 0.35)
s.lay(circle(s, 16, 15, 10), INK)
s.lay(circle(s, 16, 15, 8), GOLD)
s.lay(circle(s, 17, 16.5, 5.2), ORANGE)
s.lay(circle(s, 13.5, 12, 2.2), CREAM)
s.keep(f'{OUT}/pin.png')
for name, colour in (('pip', GOLD), ('pip_empty', rgb('3A4A3C'))):
    s = Sheet(24, 24)
    s.lay(circle(s, 12, 12, 9.5), INK)
    s.lay(circle(s, 12, 12, 7), colour)
    if name == 'pip':
        s.lay(circle(s, 10, 10, 2.4), CREAM, 0.9)
    s.keep(f'{OUT}/{name}.png')
n = 128
y, x = (np.mgrid[0:n, 0:n] + 0.5) / n * 2 - 1
far = (np.abs(x) ** 3.2 + np.abs(y) ** 3.2) ** (1 / 3.2)
edge = np.clip((far - 0.62) / 0.42, 0, 1) ** 2
Image.fromarray((np.dstack([np.ones((n, n, 3)), edge]) * 255).astype(np.uint8), 'RGBA').save(f'{OUT}/edge.png')

# ---- the frog, whose throat fills

figure = Image.open(f'{FIGURES}/frog.png').convert('RGBA')
box = figure.getbbox()
wide, high = box[2] - box[0], box[3] - box[1]
head = figure.crop((box[0], box[1], box[2], box[1] + int(high * 0.47)))
w, h, k = 160, 112, 4
scale = min((w - 12) * k / head.width, (h - 12) * k / head.height)
head = head.resize((round(head.width * scale), round(head.height * scale)), Image.LANCZOS)
sheet = Image.new('RGBA', (w * k, h * k))
sheet.paste(head, ((w * k - head.width) // 2, (h * k - head.height) // 2))
a = np.asarray(sheet) / 255.0
inside, colour = a[..., 3] > 0.5, a[..., :3]
yy, xx = np.mgrid[0:h * k, 0:w * k].astype(float)
screen = 0.5 + 0.25 * (np.cos(2 * np.pi * (xx * 0.91 + yy * 0.41) / 13) + np.cos(2 * np.pi * (yy * 0.91 - xx * 0.41) / 13))
inks = np.array([CREAM, GOLD, RED, GREEN, LIME, rgb('1D5B3E'), INK, rgb('6B3FA0'), rgb('F29AB8')])
light = np.clip(colour * 1.08, 0, 1) + (0.5 - screen[..., None]) * 0.26
flat = inks[np.argmin(((light[..., None, :] - inks) ** 2 * np.array([0.8, 1.1, 0.6])).sum(-1), -1)]
grey = gaussian_filter(colour @ np.array([0.3, 0.6, 0.1]), 1.6)
gy, gx = np.gradient(grey)
lines = np.maximum(np.clip((np.hypot(gx, gy) - 0.045) * 34, 0, 1), np.clip((0.15 - grey) * 30, 0, 1))[..., None]
flat = flat * (1 - lines) + np.array(INK) * lines
reach = 3 * k
disc = np.hypot(*np.mgrid[-reach:reach + 1, -reach:reach + 1]) <= reach
rim = gaussian_filter(binary_dilation(inside, disc).astype(float), 1.0)
cover = gaussian_filter(inside.astype(float), 0.7)[..., None]
out = np.dstack([np.array(INK) * (1 - cover) + flat * cover, rim])
out[..., :3] *= out[..., 3:]
out = out.reshape(h, k, w, k, 4).mean((1, 3))
out[..., :3] /= np.maximum(out[..., 3:], 1e-6)
Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA').save(f'{OUT}/frog.png')
print('frog.png')
s = Sheet(96, 96)
s.lay(circle(s, 48, 48, 46), INK)
s.lay(circle(s, 48, 48, 42.5), rgb('FFE27A'))
s.lay(within(circle(s, 48, 48, 42.5), dots(s, (np.hypot(s.x - 36, s.y - 34) - 22) / 60, 5)), rgb('F3A93A'))
s.lay(oval(s, 33, 30, 9, 6, -0.6), rgb('FFFBE8'))
s.keep(f'{OUT}/throat.png')

# ---- the sign over the menu

w, h, k = 460, 104, 4
image = Image.new('RGBA', (w * k, h * k))
d = ImageDraw.Draw(image)
own = np.random.default_rng(4)
shape = [(10, 16), (150, 9), (300, 11), (450, 17), (453, 88), (300, 95), (160, 94), (8, 86)]
big = lambda points, by=0: [((x + (by if x > w / 2 else -by)) * k, (y + (by if y > h / 2 else -by)) * k) for x, y in points]
d.polygon(big(shape, 4), tuple(int(255 * c) for c in INK) + (255,))
d.polygon(big(shape), (92, 52, 28, 255))
for i in range(120):
    y = own.uniform(14, 90)
    x = own.uniform(12, 400)
    long = own.uniform(20, 150)
    tone = own.integers(-16, 16)
    d.line([(x * k, y * k), (min(x + long, 446) * k, (y + own.uniform(-1.2, 1.2)) * k)], (92 + tone, 52 + tone, 28 + tone // 2, 255), int(own.uniform(2, 6)))
mask = Image.new('L', image.size)
ImageDraw.Draw(mask).polygon(big(shape, -1), 255)
font = ImageFont.truetype(f'{FONTS}/bungee_Bungee-Regular.ttf', 47 * k)
text, at = 'CROAK & ROLL', (w * k / 2, (h / 2 + 2) * k)
while d.textlength(text, font=font) > 384 * k:
    font = font.font_variant(size=font.size - 4)
d.text((at[0] + 9, at[1] + 11), text, tuple(int(255 * c) for c in INK) + (255,), font=font, anchor='mm', stroke_width=11)
d.text(at, text, tuple(int(255 * c) for c in RED) + (255,), font=font, anchor='mm', stroke_width=9)
d.text(at, text, (255, 214, 110, 255), font=font, anchor='mm')
lit = Image.new('L', image.size)
ImageDraw.Draw(lit).text(at, text, 255, font=font, anchor='mm')
picture = np.asarray(image).astype(float) / 255
t = np.clip((np.mgrid[0:h * k, 0:w * k][0] / k - 38) / 34, 0, 1)
screen = 0.5 + 0.25 * (np.cos(2 * np.pi * (np.mgrid[0:h * k, 0:w * k][1] * 0.91 + np.mgrid[0:h * k, 0:w * k][0] * 0.41) / 15) + np.cos(2 * np.pi * (np.mgrid[0:h * k, 0:w * k][0] * 0.91 - np.mgrid[0:h * k, 0:w * k][1] * 0.41) / 15))
shade = np.clip((t * 0.95 - screen) * 5 + 0.5, 0, 1) * np.asarray(lit) / 255
picture[..., :3] = picture[..., :3] * (1 - shade[..., None]) + np.array(ORANGE) * shade[..., None]
image = Image.fromarray((picture * 255 + 0.5).astype(np.uint8), 'RGBA')
halo = Image.new('RGBA', image.size)
hd, d = ImageDraw.Draw(halo), ImageDraw.Draw(image)
for i in range(24):
    x = 20 + (w - 40) * i / 23
    for y in (16.5 + 2.5 * abs(x / w - 0.5) * 2, 87.5 - 2.5 * abs(x / w - 0.5) * 2):
        hd.ellipse([(x - 6) * k, (y - 6) * k, (x + 6) * k, (y + 6) * k], (255, 190, 80, 130))
        d.ellipse([(x - 3.1) * k, (y - 3.1) * k, (x + 3.1) * k, (y + 3.1) * k], tuple(int(255 * c) for c in INK) + (255,))
        d.ellipse([(x - 2.2) * k, (y - 2.2) * k, (x + 2.2) * k, (y + 2.2) * k], (255, 244, 200, 255))
glow = gaussian_filter(np.asarray(halo).astype(float) / 255, (6, 6, 0))
picture = np.asarray(image).astype(float) / 255
picture[..., :3] = np.clip(picture[..., :3] + glow[..., 3:] * np.array([1.0, 0.66, 0.26]) * 0.75, 0, 1)
Image.fromarray((picture * 255 + 0.5).astype(np.uint8), 'RGBA').resize((w * 2, h * 2), Image.LANCZOS).save(f'{OUT}/sign.png')
print('sign.png')

# ---- the stage's mark in the editor: an open shell

s = Sheet(32, 32)
fan = lambda r: np.maximum(np.hypot((s.x - 16) * 1.18, s.y - 25) - r - 0.8 * np.cos(np.arctan2(s.x - 16, 25 - s.y) * 11), s.y - 25)
s.lay(fan(16.5) + 0.4, INK)
s.lay(fan(14.6), rgb('F6A8B4'))
for i in range(5):
    t = (i - 2) * 0.46
    s.lay(within(line(s, [(16, 25), (16 + 13 * np.sin(t), 25 - 14.5 * np.cos(t))], 1.7), fan(14.4)), rgb('B8506C'))
s.lay(np.maximum(np.abs(s.x - 16) - 14, np.abs(s.y - 27) - 2.6) - 1.0, INK)
s.lay(np.maximum(np.abs(s.x - 16) - 14, np.abs(s.y - 27) - 2.0), GOLD)
s.keep(f'{OUT}/stage.png')
