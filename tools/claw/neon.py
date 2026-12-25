"""The tubes of light: the machine's name with its frame, a planet on the wall, a bolt."""
import math

from mathutils import Vector

from joinery import G, TAU, block, rod, turned_square
from kit import bmesh, curved, dye, tube

PINK, CYAN, YELLOW, VIOLET, LIME = (1.0, 0.10, 0.36), (0.05, 0.75, 1.0), (1.0, 0.62, 0.10), (0.45, 0.20, 1.0), (0.45, 1.0, 0.20)
dye('board', (0.026, 0.022, 0.070), vein=(0.02, 0.017, 0.056), edge=(0.10, 0.09, 0.20), dirt=(0.006, 0.005, 0.016), rough=0.30, bump=0.015)
dye('neon', (1.0, 0.4, 0.6), kind='glow', glow=1.0, clear=True)

# the word, written in one go, in units of a small letter's height, and the t's bar
WORD = [(1.52, 1.52), (1.38, 1.86), (0.98, 2.02), (0.48, 1.76), (0.14, 1.20), (0.12, 0.58), (0.42, 0.10), (0.92, 0.00), (1.38, 0.24), (1.78, 0.86), (2.04, 1.52), (2.06, 1.94), (1.90, 2.04), (1.76, 1.76), (1.70, 1.10),
        (1.72, 0.44), (1.88, 0.06), (2.12, 0.08), (2.34, 0.40), (2.50, 0.96), (2.46, 0.46), (2.56, 0.08), (2.82, 0.02), (3.06, 0.30), (3.24, 0.98), (3.18, 0.44), (3.28, 0.06), (3.52, 0.10), (3.74, 0.56),
        (3.92, 1.30), (3.96, 1.76), (3.84, 1.20), (3.80, 0.50), (3.90, 0.06), (4.14, 0.06), (4.36, 0.34), (4.62, 0.82), (4.90, 0.98), (5.04, 0.78)]
REST = [(5.04, 0.78), (4.90, 0.98), (4.62, 0.90), (4.44, 0.52), (4.52, 0.14), (4.80, 0.00), (5.10, 0.18), (5.42, 0.84), (5.66, 1.60), (5.64, 1.98), (5.48, 2.04), (5.38, 1.72), (5.34, 0.90), (5.34, 0.02)]
HUMP = [(5.34, 0.02), (5.38, 0.52), (5.60, 0.94), (5.84, 0.92), (5.92, 0.60), (5.90, 0.24), (6.04, 0.02), (6.28, 0.12), (6.50, 0.42)]
BAR = [(3.50, 1.22), (3.90, 1.28), (4.32, 1.24)]
SIGN_Z = 0.46


def flat(points, steps=6):
    """A smooth line through them."""
    far = 50.0
    return [(x - far, y) for x, y in curved([(x + far, y) for x, y in points], steps)]


def round_box(x0, y0, x1, y1, r, n=7):
    out = []
    for cx, cy, start in ((x1 - r, y1 - r, 0), (x0 + r, y1 - r, 1), (x0 + r, y0 + r, 2), (x1 - r, y0 + r, 3)):
        out += [(cx + r * math.cos(TAU / 4 * (start + i / (n - 1))), cy + r * math.sin(TAU / 4 * (start + i / (n - 1)))) for i in range(n)]
    return out + [out[0]]


def star(cx, cy, r, turn=0.0, inner=0.5):
    return [(cx + (r if i % 2 == 0 else r * inner) * math.sin(TAU * i / 10 + turn), cy + (r if i % 2 == 0 else r * inner) * math.cos(TAU * i / 10 + turn)) for i in range(11)]


def lines():
    """(places in the game's axes, radius, colour, which of them go together)."""
    out = []
    on_sign = lambda points, lift=0.0: [(x, y, SIGN_Z + lift) for x, y in points]
    k, x0, y0 = 0.190, -0.815, 3.865
    # it leans a little, and rises
    word = lambda points: [(x0 + (x + 0.10 * y) * k, y0 + y * k + 0.012 * x * k) for x, y in points]
    for part in (WORD, REST, HUMP, BAR):
        out.append((on_sign(word(flat(part)), 0.010 if part is BAR else 0.0), 0.0135, PINK, 0))
    out.append((on_sign(round_box(-0.905, 3.665, 0.905, 4.435, 0.10)), 0.010, CYAN, 1))
    under = flat([(-0.62, 3.775), (-0.1, 3.752), (0.44, 3.785)])
    out.append((on_sign(under), 0.010, CYAN, 1))
    # a claw with a star in it
    cx, top = 0.690, 4.360
    out.append((on_sign([(cx, top), (cx, 4.255)]), 0.010, CYAN, 1))
    out.append((on_sign([(cx + 0.060 * math.cos(TAU * i / 20), 4.195 + 0.060 * math.sin(TAU * i / 20)) for i in range(21)]), 0.010, YELLOW, 2))
    for s in (-1, 1):
        out.append((on_sign(flat([(cx + s * 0.050, 4.155), (cx + s * 0.118, 4.075), (cx + s * 0.128, 3.970), (cx + s * 0.052, 3.880)])), 0.010, YELLOW, 2))
    out.append((on_sign(star(cx, 3.975, 0.066, 0.0)), 0.0075, PINK, 0))
    # on the wall: a planet with its ring, and two stars
    wall = lambda points, lift=0.0: [(x, y, -1.545 + lift) for x, y in points]
    px, py, r = -2.62, 3.10, 0.30
    turned = lambda a, rx, ry, t: (px + rx * math.cos(a) * math.cos(t) - ry * math.sin(a) * math.sin(t), py + rx * math.cos(a) * math.sin(t) + ry * math.sin(a) * math.cos(t))
    out.append((wall([(px + r * math.cos(TAU * i / 40), py + r * math.sin(TAU * i / 40)) for i in range(41)]), 0.014, VIOLET, 3))
    # its ring runs behind it above and before it below
    out.append((wall([turned(math.radians(158 + 224 * i / 40), 0.56, 0.135, 0.36) for i in range(41)], 0.030), 0.012, CYAN, 3))
    for x, y, q, c in ((-3.34, 3.42, 0.085, YELLOW), (-2.02, 2.74, 0.065, PINK), (-1.96, 3.50, 0.045, CYAN)):
        out.append((wall(star(x, y, q, 0.2)), 0.009, c, 3))
    # and a bolt on the right side
    side = lambda points: [(3.945, y, z) for z, y in points]
    out.append((side([(0.05, 3.62), (-0.30, 2.98), (-0.02, 2.98), (-0.20, 2.42), (0.32, 3.16), (0.05, 3.16), (0.05, 3.62)]), 0.014, YELLOW, 4))
    return out


def backs(p):
    """What the tubes hang before."""
    import kit
    outline = [(x, y - 4.05) for x, y in round_box(-0.965, 3.60, 0.965, 4.50, 0.14)[:-1]]
    p.add(kit.put(kit.slab(outline, 0.045), G(0, 4.05, SIGN_Z - 0.065)), 'board', 'root', bevel=0.010, segments=2, smooth=50)
    p.add(tube([G(x, y + 4.05, SIGN_Z - 0.043) for x, y in outline + outline[:1]], 0.013, 8), 'chrome', 'root', smooth=60)
    for x in (-0.6, 0.6):
        p.add(rod((x, 3.56, SIGN_Z - 0.10), (x, 4.30, SIGN_Z - 0.10), 0.018, 8), 'steel', 'root')
        p.add(turned_square([(-0.0, 3.595), (0, 3.612)], (0.06, 0.06), 0.01, (x, SIGN_Z - 0.10), 3), 'steel', 'root')
    # what holds them: a small clip here and there
    for places, r, _, group in lines():
        out = (1, 0, 0) if group == 4 else (0, 0, 1)
        for q in places[4:-3:14]:
            back = (q[0] + 0.05, q[1], q[2]) if group == 4 else (q[0], q[1], q[2] - 0.045)
            p.add(rod(back, q, 0.004, 6), 'chrome', 'root')


def tubes(p):
    """The light itself: a corner's colour is the tube's, its alpha says which it is of, in eighths."""
    for places, r, colour, group in lines():
        points = [G(*q) for q in places]
        clean = [points[0]] + [b for a, b in zip(points, points[1:]) if (a - b).length > 1e-4]
        bm = tube(clean, [r] * len(clean), 8)
        layer = bm.verts.layers.float_color.new('Tint')
        for v in bm.verts:
            v[layer] = (*colour, group / 8)
        p.add(bm, 'neon', 'root', smooth=180)
