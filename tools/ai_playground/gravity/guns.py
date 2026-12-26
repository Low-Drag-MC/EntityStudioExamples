"""The three guns, and the glove that holds each. A gun's origin is its grip; it shoots along -y."""
import math

from mathutils import Matrix, Vector

import kit
from kit import ball, bent, box, curved, dye, glazed, lathe, place, put, rings, spun, toward, tube
import vase  # and the looks of china

SCALE = 0.16
dye('lacquer', (0.42, 0.020, 0.016), vein=(0.26, 0.010, 0.010), edge=(0.70, 0.10, 0.06), dirt=(0.05, 0.002, 0.003), rough=0.16, bump=0.05, wear=0.35)
dye('ebony', (0.050, 0.026, 0.018), vein=(0.022, 0.011, 0.008), edge=(0.15, 0.085, 0.05), rough=0.42, kind='wood', scale=5.0, bump=0.15)
dye('hide', (0.50, 0.27, 0.11), vein=(0.33, 0.16, 0.06), edge=(0.72, 0.48, 0.26), dirt=(0.10, 0.045, 0.02), rough=0.68, bump=0.45, wear=0.7, scale=2.0)
dye('denim', (0.045, 0.085, 0.19), vein=(0.03, 0.055, 0.13), edge=(0.20, 0.28, 0.42), dirt=(0.012, 0.02, 0.05), rough=0.85, kind='cloth', scale=2.0, bump=0.5)
dye('thread', (0.78, 0.62, 0.36), vein=(0.6, 0.45, 0.22), rough=0.8, bump=0.1)
dye('dial', (0.90, 0.86, 0.74), rough=0.4, bump=0.02, wear=0.0)
dye('ink', (0.03, 0.02, 0.02), rough=0.5, wear=0.0)
dye('glass', (0.03, 0.05, 0.06), rough=0.05, wear=0.0, bump=0.0)
dye('light', (0.92, 0.95, 1.0), rough=0.2, kind='glow', glow=0.9, wear=0.0, bump=0.0)


def along(bm, y=0.0, z=0.0, x=0.0):
    """What was made up the z axis, laid along the barrel: its top forwards."""
    return kit.moved(bm, Matrix.Translation((x, y, z)) @ Matrix.Rotation(math.radians(90), 4, 'X'))


def band(r, at, thick, wide, n=26):
    return lathe([(r - thick, at - wide), (r + thick, at - wide), (r + thick * 1.5, at - wide * 0.5), (r + thick * 1.5, at + wide * 0.5), (r + thick, at + wide), (r - thick, at + wide)], n)


def grip(parts, wood='ebony'):
    """Where the hand goes: leaning back, with a guard before it. The hand closes round z 0 to -0.10."""
    rows = []
    for z, y, rx, ry in ((0.028, -0.006, 0.013, 0.026), (0.010, 0.000, 0.0145, 0.024), (-0.020, 0.008, 0.0155, 0.022), (-0.055, 0.018, 0.0165, 0.023), (-0.090, 0.030, 0.0165, 0.024), (-0.108, 0.037, 0.0185, 0.027),
                         (-0.114, 0.039, 0.0170, 0.025)):
        rows.append([(rx * math.copysign(abs(math.cos(a)) ** 0.75, math.cos(a)), y + ry * math.copysign(abs(math.sin(a)) ** 0.75, math.sin(a)), z) for a in (2 * math.pi * i / 18 for i in range(18))])
    parts.add(rings(rows), wood, 'root')
    parts.add(put(lathe([(0.0, -0.004), (0.017, -0.004), (0.0195, 0.0), (0.017, 0.006), (0.0, 0.006)], 18), (0, 0.040, -0.117), (-18, 0, 0), (1.05, 1.45, 1)), 'brass', 'root')
    guard = [(0, y, z) for y, z in bent([(-0.022, 0.012), (-0.026, -0.018), (-0.050, -0.034), (-0.072, -0.022), (-0.078, 0.004), (-0.076, 0.018)], 3)]
    parts.add(tube(guard, 0.0036, 8, flat=1.0), 'brass', 'root')
    parts.add(tube([(0, -0.046, 0.016), (0, -0.044, 0.002), (0, -0.049, -0.012), (0, -0.054, -0.020)], [0.0050, 0.0048, 0.0040, 0.0028], 8), 'iron', 'root')


def pulse(parts):
    """Quick and exact: a slender vase for a barrel, and a phial along its back."""
    grip(parts)
    # the frame, brass, from over the grip to the vase
    rows = []
    for y, half, low, high in ((0.052, 0.012, 0.022, 0.048), (0.044, 0.017, 0.016, 0.056), (0.010, 0.019, 0.012, 0.058), (-0.050, 0.019, 0.014, 0.058), (-0.095, 0.018, 0.018, 0.058), (-0.104, 0.013, 0.024, 0.052)):
        c, h = (low + high) / 2, (high - low) / 2
        rows.append([(half * math.copysign(abs(math.cos(a)) ** 0.55, math.cos(a)), y, c + h * math.copysign(abs(math.sin(a)) ** 0.55, math.sin(a))) for a in (2 * math.pi * i / 20 for i in range(20))])
    parts.add(rings(rows), 'brass', 'root')
    # the vase, its foot to the hand
    neck = curved([(0.0165, 0.332), (0.0185, 0.330), (0.0190, 0.322), (0.0140, 0.306), (0.0130, 0.286), (0.0165, 0.262), (0.0270, 0.232), (0.0310, 0.200), (0.0290, 0.165), (0.0225, 0.130), (0.0195, 0.104), (0.021, 0.096)], 3)
    parts.add(along(spun(neck, 32, repeat=1), 0, 0.036), 'vase', 'root')
    parts.add(along(lathe([(0.0, 0.30), (0.0125, 0.302), (0.0165, 0.332)], 20), 0, 0.036), 'soot', 'root')
    parts.add(along(band(0.0205, 0.103, 0.0022, 0.006), 0, 0.036), 'brass', 'root')
    parts.add(along(band(0.0135, 0.292, 0.0022, 0.004), 0, 0.036), 'brass', 'root')
    parts.add(along(lathe(curved([(0.0120, 0.318), (0.0200, 0.322), (0.0215, 0.334), (0.0200, 0.344), (0.0150, 0.350), (0.0105, 0.346), (0.0105, 0.322)], 1), 24), 0, 0.036), 'gold', 'root')
    # three wires hold it
    for a in (35, 145, 270):
        p = [(math.cos(math.radians(a)) * r, -y, 0.036 + math.sin(math.radians(a)) * r) for r, y in ((0.0215, 0.100), (0.0305, 0.150), (0.0335, 0.200), (0.0295, 0.238), (0.0165, 0.284))]
        parts.add(tube(p, 0.0016, 6), 'gold', 'root')
    # what holds the phial
    for y in (0.030, -0.074):
        parts.add(along(band(0.0128, -y, 0.0020, 0.0055, 22), 0, 0.072), 'brass', 'root')
        parts.add(put(box(0.008, 0.010, 0.012), (0, y, 0.053)), 'brass', 'root', bevel=0.0012)
    parts.add(along(lathe(curved([(0.0, -0.047), (0.007, -0.046), (0.0118, -0.040), (0.0128, -0.032), (0.0, -0.032)], 1), 20), 0, 0.072), 'brass', 'root')
    parts.add(along(lathe([(0.0, 0.080), (0.0128, 0.080), (0.0110, 0.088), (0.0050, 0.092), (0.0045, 0.104), (0.0, 0.104)], 20), 0, 0.072), 'brass', 'root')
    parts.add(tube([(0, -0.102, 0.072), (0, -0.118, 0.073), (0, -0.128, 0.066), (0, -0.132, 0.056)], 0.0032, 8), 'copper', 'root')
    # a hammer, and a pierced coin at the side
    parts.add(put(box(0.007, 0.012, 0.022, 0.7), (0, 0.050, 0.046), (-32, 0, 0)), 'iron', 'root', bevel=0.0012)
    for s in (1, -1):
        parts.add(put(lathe([(0.0055, 0.0), (0.0155, 0.0), (0.0165, 0.0012), (0.0155, 0.0024), (0.0135, 0.0016), (0.0080, 0.0016), (0.0060, 0.0026)], 24), (s * 0.0190, -0.020, 0.036), (0, s * 90, 0)), 'gold', 'root')


def phial(parts):
    parts.add(along(lathe(curved([(0.0, -0.034), (0.0098, -0.034), (0.0104, -0.030), (0.0104, 0.076), (0.0098, 0.080), (0.0, 0.080)], 1), 20), 0, 0.072), 'light', 'root')


def orb(parts):
    """It throws glue in balls: a squat pot, its mouth a bell."""
    grip(parts, 'lacquer')
    parts.add(along(lathe(curved([(0.0, -0.066), (0.020, -0.066), (0.034, -0.058), (0.040, -0.040), (0.041, -0.018), (0.036, -0.010)], 2), 28), 0, 0.062), 'brass', 'root')
    for k in range(6):
        a = 2 * math.pi * (k + 0.5) / 6
        parts.add(put(ball(0.0032, 0.0032, 0.0032, 8, 5), (0.030 * math.cos(a), 0.0615, 0.062 + 0.030 * math.sin(a))), 'iron', 'root')
    belly = curved([(0.036, 0.232), (0.040, 0.226), (0.052, 0.200), (0.062, 0.168), (0.061, 0.138), (0.050, 0.114), (0.040, 0.104)], 3)
    parts.add(along(spun(belly, 40), 0, 0.062), 'pot', 'root')
    parts.add(along(band(0.0400, 0.104, 0.0030, 0.006, 32), 0, 0.062), 'brass', 'root')
    parts.add(along(band(0.0375, 0.232, 0.0030, 0.005, 32), 0, 0.062), 'brass', 'root')
    bell = curved([(0.036, 0.234), (0.033, 0.248), (0.034, 0.266), (0.042, 0.288), (0.058, 0.306), (0.063, 0.311), (0.061, 0.316), (0.054, 0.310), (0.038, 0.290), (0.029, 0.262), (0.0, 0.250)], 2)
    parts.add(along(lathe(bell, 36), 0, 0.062), 'brass', 'root')
    # the cage of the drum, and a carrying handle of cane over it
    for a in (0, 60, 120, 180, 240, 300):
        c, s = math.cos(math.radians(a + 30)), math.sin(math.radians(a + 30))
        parts.add(tube([(0.042 * c, 0.012, 0.062 + 0.042 * s), (0.050 * c, -0.004, 0.062 + 0.050 * s), (0.053 * c, -0.046, 0.062 + 0.053 * s), (0.050 * c, -0.090, 0.062 + 0.050 * s), (0.042 * c, -0.104, 0.062 + 0.042 * s)], 0.0030, 7), 'brass', 'root')
    loop = [(0, y, z) for y, z in bent([(0.030, 0.100), (0.020, 0.128), (-0.030, 0.142), (-0.110, 0.144), (-0.150, 0.134), (-0.158, 0.116)], 3)]
    parts.add(tube(loop, 0.0056, 10), 'cane', 'root')
    for y, z in ((0.030, 0.100), (-0.158, 0.118)):
        parts.add(put(ball(0.0085, 0.0085, 0.0085, 12, 7), (0, y, z)), 'brass', 'root')
    # a dial for the hand's owner
    parts.add(put(lathe([(0.0, 0.0), (0.0150, 0.0), (0.0165, 0.002), (0.0165, 0.008), (0.0140, 0.009), (0.0135, 0.006), (0.0, 0.006)], 24), (0, 0.066, 0.062), (-90, 0, 0)), 'brass', 'root')
    parts.add(put(box(0.0014, 0.0008, 0.0085), (0.0022, 0.0736, 0.0600), (0, 38, 0)), 'lacquer', 'root')
    parts.add(put(lathe([(0.0, -0.002), (0.0138, -0.002), (0.0138, 0.0), (0.0, 0.0)], 24), (0, 0.0725, 0.062), (-90, 0, 0)), 'dial', 'root')
    for k in range(9):
        a = math.radians(-210 + 30 * k)
        parts.add(put(box(0.0012, 0.0008, 0.0030), (0.0100 * math.cos(a), 0.0732, 0.062 - 0.0100 * math.sin(a) - 0.0014)), 'ink', 'root')


def drum(parts):
    """What turns in the cage: five phials of glue round an axle. About its own middle, its axle along y."""
    for y in (-0.040, 0.040):
        parts.add(along(lathe([(0.0, y - 0.003), (0.036, y - 0.003), (0.037, y), (0.036, y + 0.003), (0.0, y + 0.003)], 26)), 'brass', 'root')
    parts.add(along(lathe([(0.006, -0.046), (0.006, 0.046)], 10)), 'iron', 'root')
    for k in range(5):
        a = 2 * math.pi * k / 5
        x, z = 0.0225 * math.cos(a), 0.0225 * math.sin(a)
        parts.add(along(lathe(curved([(0.0, -0.038), (0.0095, -0.036), (0.0115, -0.028), (0.0115, 0.028), (0.0095, 0.036), (0.0, 0.038)], 1), 14), 0, z, x), 'light', 'root')


def tether(parts):
    """A reel of gold thread, and two chopsticks to take hold with."""
    grip(parts, 'ebony')
    parts.add(along(spun(curved([(0.0225, 0.196), (0.0245, 0.192), (0.0235, 0.184), (0.0205, 0.168), (0.0230, 0.120), (0.0275, 0.070), (0.0285, 0.024), (0.0250, -0.022), (0.0225, -0.044)], 2), 30), 0, 0.042), 'limb', 'root')
    parts.add(along(lathe(curved([(0.0, -0.066), (0.011, -0.065), (0.0195, -0.056), (0.0235, -0.044), (0.0, -0.044)], 2), 24), 0, 0.042), 'brass', 'root')
    parts.add(along(band(0.0255, -0.016, 0.0026, 0.005), 0, 0.042), 'brass', 'root')
    parts.add(along(band(0.0210, 0.168, 0.0026, 0.005), 0, 0.042), 'brass', 'root')
    parts.add(along(lathe(curved([(0.0225, 0.194), (0.0255, 0.200), (0.0245, 0.210), (0.0130, 0.216), (0.0100, 0.232), (0.0070, 0.240), (0.0, 0.242)], 2), 24), 0, 0.042), 'gold', 'root')
    # the yoke the reel turns in
    for s in (1, -1):
        parts.add(tube([(s * 0.018, -0.040, 0.058), (s * 0.026, -0.040, 0.076), (s * 0.026, -0.040, 0.100)], [0.0060, 0.0056, 0.0070], 9), 'brass', 'root')
        parts.add(put(lathe([(0.0, 0.0), (0.0080, 0.0), (0.0090, 0.002), (0.0070, 0.005), (0.0, 0.006)], 16), (s * 0.028, -0.040, 0.100), (0, s * 90, 0)), 'gold', 'root')
        # the hinges of the chopsticks
        parts.add(put(ball(0.0095, 0.0095, 0.0095, 12, 7), (s * 0.026, -0.186, 0.042)), 'brass', 'root')
        parts.add(tube([(s * 0.018, -0.170, 0.042), (s * 0.027, -0.186, 0.042)], 0.0055, 8), 'brass', 'root')
    # the thread runs from the reel through an eye
    ring_ = [(0.0075 * math.cos(a), -0.128, 0.076 + 0.0075 * math.sin(a)) for a in (2 * math.pi * i / 16 for i in range(17))]
    parts.add(tube(ring_, 0.0020, 6), 'gold', 'root')
    parts.add(tube([(0, -0.128, 0.060), (0, -0.128, 0.069)], 0.0024, 6), 'gold', 'root')


def spool(parts):
    """About its axle, that lies along x."""
    turn = Matrix.Rotation(math.radians(90), 4, 'Y')
    parts.add(kit.moved(lathe(curved([(0.0, -0.0215), (0.0310, -0.0215), (0.0325, -0.0195), (0.0300, -0.0170), (0.0120, -0.0160)], 1), 28), turn), 'lacquer', 'root')
    parts.add(kit.moved(lathe(curved([(0.0120, 0.0160), (0.0300, 0.0170), (0.0325, 0.0195), (0.0310, 0.0215), (0.0, 0.0215)], 1), 28), turn), 'lacquer', 'root')
    for s in (1, -1):
        for k in range(6):
            a = 2 * math.pi * k / 6
            parts.add(put(ball(0.0026, 0.0026, 0.0014, 8, 5), (s * 0.0215, 0.0215 * math.cos(a), 0.0215 * math.sin(a)), (0, 90, 0)), 'gold', 'root')


def wound(parts):
    """The thread on the reel: it shines."""
    rows = [(0.0245 + 0.0011 * (i % 2) - 0.0022 * abs(i - 12) / 12, -0.0165 + 0.033 * i / 24) for i in range(25)]
    parts.add(kit.moved(lathe([(0.012, -0.0165), *rows, (0.012, 0.0165)], 26), Matrix.Rotation(math.radians(90), 4, 'Y')), 'light', 'root')


def stick(parts):
    """One chopstick, from its hinge along -y."""
    rows = []
    for d, half in ((-0.050, 0.0056), (-0.046, 0.0062), (0.0, 0.0062), (0.060, 0.0054), (0.118, 0.0042), (0.122, 0.0042)):
        rows.append([(half * x, -d, half * z) for x, z in ((-1, -1), (1, -1), (1, 1), (-1, 1))])
    parts.add(rings(rows), 'lacquer', 'root', bevel=0.0012)
    parts.add(along(lathe([(0.0050, 0.112), (0.0054, 0.114), (0.0044, 0.150), (0.0030, 0.176), (0.0, 0.179)], 12)), 'gold', 'root')
    parts.add(along(lathe([(0.0, -0.058), (0.0050, -0.057), (0.0066, -0.050), (0.0072, -0.046), (0.0072, -0.030), (0.0066, -0.028)], 12)), 'gold', 'root')
    for d in (0.020, 0.026):
        parts.add(along(band(0.0068, d, 0.0008, 0.0014, 14)), 'gold', 'root')


def finger(points, radii, n=10):
    return tube(points, radii, n)


def glove(parts):
    """A packer's right hand about the grip, its sleeve rolled up."""
    # the viewer's right hand: -x is its outer side here, as the thing faces -y and +x is its left
    palm = kit.flesh([put(ball(0.030, 0.034, 0.046, 16, 10), (-0.010, 0.040, -0.040), (-16, 0, 0)), put(ball(0.024, 0.030, 0.036, 14, 9), (-0.018, 0.026, -0.012)),
                      put(ball(0.026, 0.026, 0.030, 14, 9), (-0.012, 0.058, -0.074)), put(ball(0.020, 0.024, 0.024, 12, 8), (0.012, 0.044, -0.012))], 0.004, 5, 900)[0]
    parts.add(palm, 'hide', 'root', smooth=80)
    for i, (z, r) in enumerate(((-0.012, 0.0105), (-0.036, 0.0110), (-0.060, 0.0105), (-0.082, 0.0095))):
        y = 0.012 + 0.30 * (-z - 0.012)
        if i == 0:
            # along the frame, off the trigger
            line = [(-0.030, 0.022, 0.004), (-0.031, -0.006, 0.010), (-0.028, -0.034, 0.012), (-0.024, -0.056, 0.012)]
            parts.add(finger(line, [r * 1.05, r, r * 0.94, r * 0.80]), 'hide', 'root', smooth=80)
            parts.add(put(ball(r * 0.80, r * 0.80, r * 0.80, 10, 6), line[-1]), 'hide', 'root', smooth=80)
            continue
        line = [(-0.028, y + 0.012, z), (-0.031, y - 0.012, z + 0.002), (-0.021, y - 0.032, z + 0.001), (0.000, y - 0.038, z), (0.017, y - 0.030, z - 0.001), (0.022, y - 0.018, z - 0.002)]
        parts.add(finger(line, [r * 1.1, r * 1.04, r, r, r * 0.92, r * 0.78]), 'hide', 'root', smooth=80)
        parts.add(put(ball(r * 0.80, r * 0.80, r * 0.80, 10, 6), line[-1]), 'hide', 'root', smooth=80)
    thumb = [(0.010, 0.048, -0.020), (0.024, 0.030, 0.002), (0.027, 0.008, 0.016), (0.025, -0.012, 0.022)]
    parts.add(finger(thumb, [0.0150, 0.0135, 0.0120, 0.0095]), 'hide', 'root', smooth=80)
    parts.add(put(ball(0.0095, 0.0095, 0.0095, 10, 6), thumb[-1]), 'hide', 'root', smooth=80)
    # seams over the back
    for z in (-0.024, -0.048, -0.070):
        y = 0.012 + 0.30 * (-z - 0.012)
        parts.add(tube([(-0.034, y + 0.020, z), (-0.036, y + 0.036, z - 0.002), (-0.031, y + 0.054, z - 0.004)], 0.0016, 5), 'thread', 'root')
    # wrist, cuff, forearm: back and down out of sight
    axis = [Vector((-0.012, 0.062, -0.062)), Vector((-0.018, 0.104, -0.092)), Vector((-0.030, 0.170, -0.132)), Vector((-0.050, 0.270, -0.190)), Vector((-0.075, 0.420, -0.275))]
    parts.add(tube(axis[:3], [0.029, 0.031, 0.038], 18), 'hide', 'root', smooth=80)
    parts.add(tube([axis[1].lerp(axis[2], 0.90), axis[1].lerp(axis[2], 0.98), axis[1].lerp(axis[2], 1.06)], [0.040, 0.0425, 0.040], 20), 'thread', 'root', smooth=60)
    parts.add(tube([axis[2].lerp(axis[3], 0.02), axis[3], axis[4]], [0.034, 0.040, 0.046], 18), 'denim', 'root', smooth=80)
    parts.add(tube([axis[2].lerp(axis[3], t) for t in (0.16, 0.20, 0.44, 0.48)], [0.040, 0.0445, 0.0465, 0.042], 20), 'denim', 'root', smooth=50)


NODES = {'pulse': pulse, 'phial': phial, 'orb': orb, 'drum': drum, 'tether': tether, 'spool': spool, 'wound': wound, 'stick': stick, 'glove': glove}
dye('copper', (0.80, 0.34, 0.16), vein=(0.5, 0.18, 0.08), edge=(1.0, 0.62, 0.40), rough=0.3, metal=1.0, bump=0.08)


def pose(o, kit, folder):
    """Each gun as its owner has it before them, and from its side."""
    import bpy
    copies = {}

    def put_(name, base, x, at=(0, 0, 0), rot=(0, 0, 0)):
        c = bpy.data.objects.new(name + base, o[name].data)
        bpy.context.scene.collection.objects.link(c)
        c.matrix_world = Matrix.Translation((x, 0, 1.0)) @ place(at, rot)
        return c
    for i, gun in enumerate(('pulse', 'orb', 'tether')):
        x = i * 1.2
        put_(gun, gun, x)
        put_('glove', gun, x)
        if gun == 'pulse':
            put_('phial', gun, x)
        if gun == 'orb':
            put_('drum', gun, x, (0, -0.046, 0.062))
        if gun == 'tether':
            put_('spool', gun, x, (0, -0.040, 0.100))
            put_('wound', gun, x, (0, -0.040, 0.100))
            for s in (1, -1):
                put_('stick', gun + str(s), x, (s * 0.026, -0.186, 0.042), (0, 0, s * 7))
    for one in o.values():
        one.hide_render = True
    for i, gun in enumerate(('pulse', 'orb', 'tether')):
        x = i * 1.2
        kit.shoot(f'{folder}/view_{gun}_mine.png', (x + 0.27, 0.42, 1.25), (x + 0.10, -1.6, 0.95), 26, (900, 620), 48)
        kit.shoot(f'{folder}/view_{gun}_side.png', (x - 0.62, -0.28, 1.14), (x, -0.10, 1.02), 50, (900, 620), 48)
