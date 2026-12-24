"""The vase man: a plum vase for a body, a bowl for a hat, brass at the joints, soup spoons for feet, broken plates for hands."""
import math

from mathutils import Matrix, Vector

import kit
from body import Human
from kit import ball, box, curved, dye, glazed, lathe, place, put, rings, spun, toward, tube

SIZE = 1.8
BODY = Human(hip=0.80, hip_x=0.125, knee=0.455, ankle=0.11, waist=0.90, chest=1.04, neck=1.42, head=1.50, top=1.80, shoulder_x=0.335, shoulder=1.285,
             elbow=1.02, wrist=0.75, fist=0.05, clav=0.17, extra=(('hat', (0, 0, 1.60), (0, 0, 1.80), 'head'),))
SHAPES = {}
BROKEN = {'body': (('chest', 'waist'), 9), 'hat': (('hat',), 3), 'head': (('head', 'neck'), 1), 'hips': (('hips',), 2),
          **{part + side: ((bone + '.' + side,), 1) for side in 'LR' for part, bone in (('arm', 'uarm'), ('fore', 'farm'), ('hand', 'hand'), ('thigh', 'thigh'), ('shin', 'shin'), ('foot', 'foot'))}}

for sheet in ('vase', 'dome', 'limb', 'cup', 'pot', 'pipe', 'plate', 'urn'):
    dye(sheet, (0.9, 0.92, 0.94), kind='china', sheet=sheet, rough=0.10, bump=0.05, round=0.004, wear=0.0, dirt=(0.16, 0.13, 0.11))
dye('white', (0.88, 0.905, 0.925), vein=(0.80, 0.84, 0.88), rough=0.12, bump=0.05, wear=0.0, dirt=(0.20, 0.17, 0.15), round=0.004)
dye('biscuit', (0.80, 0.74, 0.66), rough=0.85, bump=0.35, wear=0.1, dirt=(0.35, 0.28, 0.22))
dye('brass', (0.83, 0.52, 0.16), vein=(0.55, 0.30, 0.09), edge=(1.0, 0.80, 0.42), dirt=(0.10, 0.05, 0.02), rough=0.26, metal=1.0, bump=0.08, round=0.006)
dye('gold', (0.95, 0.62, 0.18), vein=(0.80, 0.46, 0.12), edge=(1.0, 0.82, 0.45), rough=0.22, metal=1.0, bump=0.12, wear=0.2, round=0.004)
dye('iron', (0.030, 0.030, 0.034), vein=(0.05, 0.035, 0.03), edge=(0.22, 0.20, 0.18), rough=0.45, metal=0.85, bump=0.14)
dye('soot', (0.012, 0.010, 0.010), rough=0.9, wear=0.0)
dye('ruby', (0.55, 0.012, 0.02), vein=(0.4, 0.0, 0.01), edge=(0.9, 0.1, 0.08), rough=0.08, bump=0.0)
dye('ember', (1.0, 0.36, 0.07), kind='glow', glow=0.8, rough=0.4)
dye('cane', (0.62, 0.40, 0.17), vein=(0.40, 0.23, 0.08), edge=(0.80, 0.60, 0.32), rough=0.5, bump=0.2)
dye('eye', (1.0, 0.16, 0.03), kind='glow', glow=1.0, rough=0.2)
dye('pupil', (1.0, 0.62, 0.25), kind='glow', glow=1.0, rough=0.2)


TORSO = curved([(0.118, 1.462), (0.126, 1.468), (0.129, 1.458), (0.110, 1.436), (0.088, 1.418), (0.090, 1.398), (0.150, 1.374), (0.225, 1.325), (0.268, 1.255),
                (0.272, 1.170), (0.245, 1.060), (0.200, 0.950), (0.165, 0.860), (0.152, 0.805), (0.155, 0.770)], 3)


def rivets(parts, bone, z, r, count, size, material='brass'):
    for i in range(count):
        a = 2 * math.pi * (i + 0.5) / count
        parts.add(put(ball(size, size, size, 8, 5), (r * math.cos(a), r * math.sin(a), z)), material, bone)


def ring(z, r, thick, high=None, n=24):
    """A band of metal round the z axis."""
    high = high or thick
    return lathe([(r - thick, z - high), (r, z - high), (r + thick * 0.75, z - high * 0.5), (r + thick * 0.75, z + high * 0.5), (r, z + high), (r - thick, z + high)], n)


def blade(centre, big, chord, out, thick=0.013, cols=16, rows=4, tilt=0.0):
    """What is left of a plate that broke across, its rim forward and down. chord: how far back from its middle it broke."""
    import random
    rng = random.Random(5)
    ragged = [rng.uniform(-0.028, 0.028) for _ in range(cols + 1)]
    turn = Matrix.Rotation(math.radians(tilt), 4, 'X')
    import bmesh
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    sides, seam = [], []
    for face in (0, 1):
        grid = []
        for c in range(cols + 1):
            t = 2 * c / cols - 1
            angle = math.asin(max(-1, min(1, t))) if abs(t) < 1 else math.copysign(math.pi / 2, t)
            back = chord + (ragged[c] if 0 < c < cols else 0.0)
            z0, z1 = t * big * math.sqrt(max(0.0, 1 - (chord / big) ** 2)), big * math.sin(angle)
            y0, y1 = back, -big * math.cos(angle)
            row = []
            for k in range(rows + 1):
                s = k / rows
                y, z = y0 + (y1 - y0) * s, z0 + (z1 - z0) * s
                far = math.hypot(y, z) / big
                dish = 0.035 * (max(0.0, far - 0.55) / 0.45) ** 1.6
                x = (-dish if out else dish) + (thick / 2 if face == 0 else -thick / 2) * (1.0 if k < rows else 0.45)
                p = turn @ Vector((x, y, z))
                v = bm.verts.new(p + Vector(centre))
                a = math.atan2(z, y)
                v[own] = (math.cos(a), math.sin(a), min(1.0, far))
                row.append(v)
                if k == 0 and face == 0:
                    seam.append(p + Vector(centre) - turn @ Vector((thick / 2, 0, 0)))
            grid.append(row)
        sides.append(grid)
    for face, grid in enumerate(sides):
        for c in range(cols):
            for k in range(rows):
                q = (grid[c][k], grid[c + 1][k], grid[c + 1][k + 1], grid[c][k + 1])
                bm.faces.new(q if face else tuple(reversed(q)))
    a, b = sides
    for c in range(cols):
        bm.faces.new((a[c][0], a[c + 1][0], b[c + 1][0], b[c][0]))
        bm.faces.new((a[c][rows], b[c][rows], b[c + 1][rows], a[c + 1][rows]))
    for end in (0, cols):
        for k in range(rows):
            bm.faces.new((a[end][k], b[end][k], b[end][k + 1], a[end][k + 1]))
    return bm, seam


def segment(top, foot, r, neck=0.62, waist=0.55, swell=0.30):
    """A small vase between two joints, its shoulders up."""
    high = top - foot
    return curved([(r * neck * 0.8, top), (r * neck, top - 0.03 * high), (r * neck * 0.92, top - 0.08 * high), (r, top - swell * high), (r * 0.94, top - 0.52 * high),
                   (r * waist, top - 0.86 * high), (r * waist * 1.08, foot + 0.02 * high), (r * waist * 0.8, foot)], 2)


def at_x(bm, x, y=0.0):
    return put(bm, (x, y, 0))


def model(parts):
    # the body
    parts.add(spun(TORSO, 44, sheet=(0.0, 0.99)), 'vase', 'chest')
    parts.add(lathe([(0.0, 0.762), (0.120, 0.762), (0.155, 0.770)], 32), 'biscuit', 'chest')
    parts.add(lathe(curved([(0.0, 1.30), (0.075, 1.31), (0.080, 1.42), (0.112, 1.462)], 2), 28), 'soot', 'chest')
    parts.add(ring(0.772, 0.158, 0.012, 0.014, 40), 'brass', 'chest')
    parts.add(ring(1.408, 0.090, 0.010, 0.010, 36), 'brass', 'chest')
    # what it stands on: an iron spine, and a cup turned over for hips
    parts.add(put(lathe([(0.055, 0.70), (0.062, 0.72), (0.062, 0.79), (0.05, 0.80)], 18), (0, 0, 0)), 'iron', 'waist')
    hips = curved([(0.0, 0.856), (0.060, 0.856), (0.120, 0.846), (0.165, 0.815), (0.182, 0.770), (0.184, 0.735), (0.186, 0.728), (0.176, 0.726), (0.166, 0.735), (0.150, 0.770), (0.0, 0.79)], 2)
    parts.add(put(spun(hips, 32, sheet=(1.0, 0.0)), (0, 0, -0.07)), 'cup', 'hips')
    parts.add(put(ball(0.075, 0.062, 0.062, 12, 7), (0, 0, 0.745)), 'brass', 'hips')
    # the head: a lantern of iron in the vase's mouth, one eye in it, and a bowl over all
    parts.add(lathe(curved([(0.050, 1.40), (0.078, 1.44), (0.094, 1.49), (0.097, 1.55), (0.088, 1.61), (0.060, 1.64)], 2), 28), 'iron', 'head')
    for z in (1.462, 1.632):
        parts.add(ring(z, 0.090 if z < 1.5 else 0.078, 0.008, 0.008, 30), 'brass', 'head')
    parts.add(put(lathe(curved([(0.076, 0.0), (0.080, 0.022), (0.068, 0.036), (0.056, 0.034), (0.054, 0.020), (0.0, 0.020)], 1), 26), (0, -0.076, 1.540), (90, 0, 0)), 'brass', 'head')
    parts.add(put(ball(0.057, 0.057, 0.024, 22, 8), (0, -0.097, 1.540), (90, 0, 0)), 'eye', 'head')
    parts.add(put(ball(0.021, 0.021, 0.012, 14, 6), (0, -0.115, 1.540), (90, 0, 0)), 'pupil', 'head')
    for s in (1, -1):
        parts.add(put(box(0.012, 0.012, 0.10), (s * 0.074, -0.062, 1.49), (0, 0, 0)), 'brass', 'head')
    hat = curved([(0.0, 1.812), (0.060, 1.810), (0.064, 1.800), (0.064, 1.800), (0.058, 1.782), (0.105, 1.768), (0.170, 1.728), (0.212, 1.668), (0.232, 1.600), (0.238, 1.592)], 2)
    under = curved([(0.238, 1.592), (0.228, 1.590), (0.216, 1.612), (0.196, 1.668), (0.155, 1.715), (0.09, 1.745), (0.0, 1.750)], 2)
    tip = place((0, 0.004, 0.012), (9, 0, 0))
    tip = Matrix.Translation((0, 0, 1.60)) @ Matrix.Rotation(math.radians(9), 4, 'X') @ Matrix.Translation((0, 0.006, -1.60))
    parts.add(kit.moved(spun(hat, 40), tip), 'dome', 'hat')
    parts.add(kit.moved(lathe(under, 40), tip), 'white', 'hat')
    parts.add(kit.moved(lathe([(0.030, 1.60), (0.036, 1.70), (0.05, 1.75)], 14), tip), 'iron', 'hat')
    # arms
    for s, side in ((1, '.L'), (-1, '.R')):
        x = s * BODY.m['shoulder_x']
        parts.add(tube([(s * 0.21, 0, 1.285), (s * 0.27, 0, 1.293), (x, 0, 1.285)], 0.022, 12), 'iron', 'clav' + side)
        parts.add(put(lathe(curved([(0.046, 0.0), (0.058, 0.006), (0.052, 0.020), (0.034, 0.030), (0.026, 0.05)], 2), 22), (s * 0.236, 0, 1.285), (0, s * 90, 0)), 'brass', 'chest')
        parts.add(put(ball(0.062, 0.062, 0.062, 14, 8), (x, 0, 1.285)), 'brass', 'uarm' + side)
        # a little cup over the shoulder, as a pauldron
        pad = curved([(0.0, 0.092), (0.030, 0.090), (0.066, 0.072), (0.090, 0.036), (0.099, -0.010), (0.102, -0.014), (0.094, -0.016), (0.080, 0.03), (0.05, 0.062), (0.0, 0.068)], 3)
        parts.add(put(spun(pad, 22, sheet=(1.0, 0.1)), (x + s * 0.012, 0, 1.290), (0, s * 28, 0)), 'cup', 'uarm' + side)
        parts.add(at_x(lathe([(0.016, 1.02), (0.016, 1.27)], 10), x), 'iron', 'uarm' + side)
        parts.add(at_x(spun(segment(1.225, 1.070, 0.058, 0.7, 0.7), 18), x), 'limb', 'uarm' + side)
        parts.add(put(ball(0.042, 0.042, 0.042, 12, 7), (x, 0, 1.02)), 'brass', 'farm' + side)
        parts.add(at_x(spun(segment(0.985, 0.800, 0.070, 0.6, 0.52), 20), x), 'limb', 'farm' + side)
        parts.add(at_x(lathe([(0.018, 0.74), (0.018, 1.0)], 10), x), 'iron', 'farm' + side)
        # the hand: a brass clamp that holds what is left of a plate
        parts.add(put(ball(0.034, 0.034, 0.034, 10, 6), (x, 0, 0.765)), 'brass', 'hand' + side)
        parts.add(put(box(0.034, 0.080, 0.075), (x, -0.012, 0.685)), 'brass', 'hand' + side, bevel=0.007)
        for dy in (-0.030, 0.012):
            parts.add(put(lathe([(0.0, -0.026), (0.010, -0.026), (0.010, 0.026), (0.0, 0.026)], 10), (x, dy, 0.708), (0, 90, 0)), 'iron', 'hand' + side)
        piece, seam = blade((x, 0.060, 0.565), 0.205, 0.060, s > 0, tilt=-20)
        parts.add(piece, 'plate', 'hand' + side)
        parts.add(tube(seam, 0.0085, 6), 'gold', 'hand' + side)
    # legs
    for s, side in ((1, '.L'), (-1, '.R')):
        x = s * BODY.m['hip_x']
        parts.add(put(ball(0.052, 0.052, 0.052, 12, 7), (x, 0, 0.700)), 'brass', 'thigh' + side)
        parts.add(at_x(lathe([(0.018, 0.47), (0.018, 0.80)], 10), x), 'iron', 'thigh' + side)
        parts.add(at_x(spun(segment(0.690, 0.500, 0.070, 0.75, 0.62), 20), x), 'limb', 'thigh' + side)
        parts.add(put(ball(0.046, 0.046, 0.046, 12, 7), (x, 0, 0.455)), 'brass', 'shin' + side)
        knee = curved([(0.0, 0.050), (0.026, 0.047), (0.050, 0.030), (0.062, 0.004), (0.064, 0.0), (0.056, 0.0), (0.04, 0.022), (0.0, 0.034)], 3)
        parts.add(put(spun(knee, 18, sheet=(1.0, 0.1)), (x, -0.026, 0.458), (90, 0, 0)), 'cup', 'shin' + side)
        parts.add(at_x(lathe([(0.017, 0.11), (0.017, 0.45)], 10), x), 'iron', 'shin' + side)
        parts.add(at_x(spun(segment(0.418, 0.158, 0.078, 0.62, 0.46, 0.26), 22), x), 'limb', 'shin' + side)
        parts.add(put(ball(0.036, 0.036, 0.036, 12, 6), (x, 0, 0.118)), 'brass', 'foot' + side)
        # a soup spoon, its bowl the toes
        rows = []
        for y, half, low, high in ((0.085, 0.020, 0.030, 0.052), (0.050, 0.036, 0.004, 0.072), (0.0, 0.043, 0.0, 0.088), (-0.050, 0.050, 0.0, 0.082), (-0.100, 0.064, 0.0, 0.070),
                                   (-0.150, 0.068, 0.0, 0.060), (-0.190, 0.056, 0.003, 0.050), (-0.215, 0.030, 0.010, 0.040)):
            middle, tall = (low + high) / 2, (high - low) / 2
            rows.append([(x + half * math.copysign(abs(math.cos(a)) ** 0.8, math.cos(a)), y, middle + tall * math.copysign(abs(math.sin(a)) ** 0.8, math.sin(a)))
                         for a in (2 * math.pi * i / 14 for i in range(14))])
        spoon = rings(rows)
        own = spoon.verts.layers.float_vector.new('Own')
        for v in spoon.verts:
            a = math.atan2(v.co.z - 0.04, v.co.x - x)
            v[own] = (math.cos(a), math.sin(a), 0.06 + 0.9 * (0.085 - v.co.y) / 0.30)
        parts.add(spoon, 'cup', 'foot' + side, smooth=60)
        parts.add(put(lathe(curved([(0.030, 0.0), (0.040, 0.004), (0.038, 0.016), (0.028, 0.022)], 2), 20), (x, 0, 0.082)), 'brass', 'foot' + side)
