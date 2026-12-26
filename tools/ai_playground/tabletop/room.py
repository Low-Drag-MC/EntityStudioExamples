"""The nursery round the field, on Christmas Eve: what stands there is not in play. A front is to -y, the foot on z = 0."""
import math
import random

from mathutils import Vector

import mice  # noqa: F401, for its dyes
from kit import ball, between, box, curved, dye, flesh, lathe, lerp, paint, petal, put, rings, shell, slab, spread, toward, tube
from pieces import block, cup, disc, letters, rod, turned
from things import sheet_of
from toy_houses import drum, lettered, star

dye('board', (0.560, 0.520, 0.440), vein=(0.47, 0.43, 0.36), edge=(0.30, 0.20, 0.11), dirt=(0.12, 0.09, 0.06), rough=0.42, wear=0.35, bump=0.06, scale=0.6)
dye('burrow', (0.150, 0.075, 0.032), edge=(0.30, 0.17, 0.08), dirt=(0.05, 0.02, 0.01), rough=0.9, bump=0.3)
dye('rugged', (0.5, 0.5, 0.5), kind='paper', sheet='rug', rough=0.95, bump=0.9, clear=True)
dye('fringe', (0.560, 0.470, 0.310), edge=(0.72, 0.64, 0.46), rough=0.95, bump=0.5, scale=3.0)
dye('papered', (0.5, 0.5, 0.5), kind='paper', sheet='wallpaper', rough=0.85, bump=0.05, clear=True)
dye('night', (0.5, 0.5, 0.5), kind='paper', sheet='night', rough=0.2, bump=0.0, clear=True, glow=0.8)
dye('ship', (0.5, 0.5, 0.5), kind='paper', sheet='ship', rough=0.6, bump=0.05, clear=True)
dye('ancestor', (0.5, 0.5, 0.5), kind='paper', sheet='ancestor', rough=0.5, bump=0.05, clear=True)
dye('drape', (0.300, 0.034, 0.040), vein=(0.21, 0.022, 0.027), edge=(0.50, 0.13, 0.13), dirt=(0.05, 0.004, 0.006), rough=0.85, bump=0.12, scale=0.9)
dye('cord', (0.700, 0.460, 0.140), vein=(0.42, 0.25, 0.06), edge=(0.92, 0.74, 0.40), rough=0.6, bump=0.4, scale=3.0)
dye('snow', (0.800, 0.860, 0.960), vein=(0.68, 0.76, 0.90), edge=(0.95, 0.97, 1.0), dirt=(0.42, 0.52, 0.72), rough=0.85, bump=0.15)
dye('mahogany', (0.190, 0.058, 0.026), vein=(0.10, 0.026, 0.012), edge=(0.44, 0.19, 0.09), dirt=(0.04, 0.012, 0.006), rough=0.34, kind='wood', bump=0.06, scale=1.1)
dye('needles', (0.030, 0.120, 0.046), vein=(0.018, 0.082, 0.034), edge=(0.085, 0.230, 0.090), dirt=(0.006, 0.026, 0.012), rough=0.75, bump=0.2, wear=0.9, scale=2.0)
dye('bark', (0.150, 0.080, 0.040), rough=0.95, bump=0.8, scale=2.0)
dye('ballRed', (0.560, 0.018, 0.020), edge=(0.80, 0.14, 0.12), dirt=(0.12, 0.004, 0.004), rough=0.10, metal=0.6, bump=0.0)
dye('ballGold', (0.900, 0.560, 0.130), edge=(1.0, 0.84, 0.46), dirt=(0.26, 0.12, 0.02), rough=0.12, metal=0.8, bump=0.0)
dye('ballBlue', (0.050, 0.150, 0.480), edge=(0.22, 0.38, 0.74), dirt=(0.01, 0.03, 0.12), rough=0.10, metal=0.6, bump=0.0)
dye('flame', (1.0, 0.640, 0.200), kind='glow', glow=1.0, rough=0.6, clear=True)
dye('candle', (0.880, 0.800, 0.640), edge=(0.98, 0.94, 0.84), rough=0.45, bump=0.05)
dye('wrapGreen', (0.050, 0.200, 0.110), vein=(0.62, 0.55, 0.38), edge=(0.20, 0.40, 0.26), rough=0.4, kind='spots', period=9.0, bump=0.05)
dye('wrapStripe', (0.760, 0.700, 0.600), vein=(0.500, 0.035, 0.035), edge=(0.90, 0.86, 0.78), rough=0.4, kind='stripes', period=0.160, axis='X', bump=0.05)
dye('wrapBlue', (0.070, 0.130, 0.330), vein=(0.70, 0.62, 0.40), edge=(0.22, 0.30, 0.52), rough=0.4, kind='spots', period=6.0, bump=0.05)
dye('ribbon', (0.620, 0.030, 0.034), vein=(0.46, 0.018, 0.022), edge=(0.86, 0.26, 0.22), dirt=(0.14, 0.006, 0.006), rough=0.35, bump=0.04)
dye('ribbonGold', (0.860, 0.560, 0.160), vein=(0.66, 0.38, 0.08), edge=(1.0, 0.84, 0.48), rough=0.30, metal=0.4, bump=0.04)
dye('toffee', (0.360, 0.190, 0.085), rough=0.96, kind='skin', bump=1.0, scale=3.4, spotted=0.0, edge=(0.5, 0.4, 0.3))
dye('sole', (0.620, 0.460, 0.300), edge=(0.80, 0.68, 0.52), rough=0.9, kind='cloth', scale=2.0, bump=0.2)
dye('stitch', (0.050, 0.030, 0.022), rough=0.8, bump=0.1)
dye('chestBlue', (0.075, 0.190, 0.300), vein=(0.05, 0.14, 0.23), edge=(0.46, 0.33, 0.19), dirt=(0.014, 0.034, 0.055), rough=0.45, wear=0.95, bump=0.10, scale=1.0)
dye('yarn', (0.560, 0.120, 0.170), vein=(0.40, 0.07, 0.11), edge=(0.80, 0.36, 0.40), dirt=(0.12, 0.016, 0.026), rough=0.95, bump=0.5, scale=3.0)
dye('milk', (0.800, 0.760, 0.680), rough=0.3, bump=0.0)

WALL = 2.6


def pictured(where, wide, high, us=(0, 1), vs=(0, 1), flip=False):
    """A flat picture standing in x and z, seen from -y; where is its foot's middle."""
    import bmesh
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    x, y, z = where
    corners = [(-wide / 2, 0, us[0], vs[0]), (wide / 2, 0, us[1], vs[0]), (wide / 2, high, us[1], vs[1]), (-wide / 2, high, us[0], vs[1])]
    made = []
    for a, b, u, v in corners:
        vert = bm.verts.new((x + a, y, z + b))
        vert[own] = (u, v, 0)
        made.append(vert)
    bm.faces.new(made)
    return bm


# ---- the wall

SKIRT = [(0.200, 0.0), (-0.060, 0.0), (-0.060, 0.170), (-0.044, 0.196), (-0.020, 0.206), (0.0, 0.240), (0.0, 1.180), (-0.018, 1.206), (-0.050, 1.226), (-0.060, 1.262), (-0.050, 1.300), (-0.016, 1.322), (0.010, 1.380), (0.200, 1.380)]


def skirting(p, hole=False):
    """As long as a mouse is from a crumb: the board at the wall's foot."""
    bm = rings([[Vector((s * WALL / 2, y, z)) for y, z in SKIRT] for s in (-1, 1)])
    if hole:
        bm = bitten(bm)
    with p.one():
        p.add(bm, 'board', smooth=30)
        for z in (0.330, 1.060):
            p.add(put(slab([(-WALL / 2, 0), (WALL / 2, 0), (WALL / 2, 0.030), (-WALL / 2, 0.030)], 0.024), (0, 0, z)), 'board', smooth=30, bevel=0.006) if not hole else None


def bitten(bm):
    """The same with a mouse's door gnawed into it."""
    import bmesh
    import bpy
    rng = random.Random(3)
    edge = []
    for i in range(25):
        a = math.pi * i / 24
        r = 0.330 + 0.020 * math.sin(5 * a + 1) + 0.016 * (rng.random() - 0.5)
        edge.append((-r * math.cos(a), 0.330 + r * 1.06 * math.sin(a)))
    outline = [(-0.325, -0.1)] + edge + [(0.330, -0.1)]
    objs = []
    for made in (bm, slab(outline, 1.0)):
        bmesh.ops.recalc_face_normals(made, faces=made.faces)
        mesh = bpy.data.meshes.new('cut')
        made.to_mesh(mesh)
        made.free()
        obj = bpy.data.objects.new('cut', mesh)
        bpy.context.scene.collection.objects.link(obj)
        objs.append(obj)
    mod = objs[0].modifiers.new('door', 'BOOLEAN')
    mod.object, mod.operation, mod.solver = objs[1], 'DIFFERENCE', 'EXACT'
    deps = bpy.context.evaluated_depsgraph_get()
    out = bmesh.new()
    out.from_object(objs[0], deps)
    for obj in objs:
        bpy.data.objects.remove(obj)
    return out


def burrow(p):
    """The board with the mice's front door, a lantern at it, and a parlour behind."""
    skirting(p, True)
    with p.one():
        n = 18
        way = [(-0.360 * math.cos(math.pi * i / n), 0.330 + 0.380 * math.sin(math.pi * i / n)) for i in range(n + 1)]
        way = [(-0.360, 0.0)] + way + [(0.360, 0.0)]
        p.add(sheet_of(lambda i, y: Vector((way[i][0], y, way[i][1])), list(range(len(way) - 1, -1, -1)), (0.02, 0.75)), 'burrow', smooth=60, open_=True)
        p.add(put(box(0.80, 0.04, 0.90), (0, 0.76, 0)), 'burrow', smooth=30)
        p.add(put(box(0.80, 0.80, 0.012), (0, 0.38, 0)), 'oak', smooth=30)
        # inside: a lamp, a rug of a stamp, a bed of a matchbox drawer
        p.add(put(ball(0.045, n=12, m=8), (0.06, 0.52, 0.520)), 'flame', smooth=80)
        rod(p, (0.06, 0.52, 0.560), (0.06, 0.52, 0.720), 0.008, 'iron', 6)
        p.add(put(box(0.190, 0.300, 0.070), (-0.180, 0.55, 0.012)), 'card', smooth=30)
        p.add(put(box(0.170, 0.200, 0.050), (-0.180, 0.51, 0.060)), 'pink', bevel=0.012, smooth=60)
        p.add(put(box(0.120, 0.060, 0.035), (-0.180, 0.65, 0.090)), 'wool', bevel=0.012, smooth=60)
    with p.one():
        p.add(put(box(0.420, 0.260, 0.014), (0, -0.200, 0)), 'straw', bevel=0.004, smooth=30)
        # a lantern on a bent pin by the door
        p.add(tube([(0.470, 0.0, 0.830), (0.470, -0.090, 0.850), (0.470, -0.130, 0.800)], 0.009, 6), 'iron', smooth=80)
        turned(p, (0.470, -0.130, 0.640), [(0.040, 0), (0.044, 0.010), (0.036, 0.016), (0.036, 0.100), (0.044, 0.106), (0.020, 0.140), (0.0005, 0.150)], 'brass', n=12)
        turned(p, (0.470, -0.130, 0.654), [(0.040, 0), (0.043, 0.040), (0.040, 0.080)], 'flame', n=12)
        p.add(put(letters('M . K .', 0.095, 0.012), (0, -0.004, 0.850)), 'brass', smooth=30)


GAP = (2.35, 6.55)  # the window's foot and head


def papered(p):
    """One repeat of the wall's paper."""
    p.add(pictured((0, 0, 0), WALL, WALL), 'papered', open_=True, smooth=30)


def window(p):
    """The window with its curtains; its foot's middle is on the floor below it, the wall at y = 0. It stands before the wall, for no
    one looks along it."""
    wide, low, high = 4.2, *GAP
    with p.one():
        p.add(pictured((0, -0.012, low - 0.1), wide + 0.6, high - low + 0.2, (0, 1), (0.02, 0.95)), 'night', open_=True, smooth=30)
    with p.one():
        t = 0.200
        for s in (1, -1):
            p.add(put(box(t, 0.30, high - low + 0.36), (s * (wide / 2 + t / 2), -0.15, low - 0.20)), 'board', bevel=0.020, smooth=30)
        p.add(put(box(wide + 0.70, 0.32, 0.220), (0, -0.16, high)), 'board', bevel=0.020, smooth=30)
        p.add(put(box(wide + 1.00, 0.60, 0.110), (0, -0.30, low - 0.110)), 'board', bevel=0.030, smooth=30)
        p.add(put(box(wide + 0.60, 0.18, 0.200), (0, -0.09, low - 0.310)), 'board', bevel=0.020, smooth=30)
        p.add(put(box(0.150, 0.120, high - low), (0, -0.080, low)), 'board', bevel=0.016, smooth=30)
        for z in (0.36, 0.70):
            p.add(put(box(wide, 0.070, 0.075), (0, -0.080, low + (high - low) * z)), 'board', bevel=0.012, smooth=30)
        for x in (-wide / 4, wide / 4):
            p.add(put(box(0.070, 0.070, high - low), (x, -0.080, low)), 'board', bevel=0.012, smooth=30)
        turned(p, (0.120, -0.140, low + 1.72), [(0.030, 0), (0.026, 0.030), (0.050, 0.060), (0.040, 0.090), (0.0005, 0.095)], 'brass', (90, 0, 0), 12)
    with p.one():
        # snow in the corners of the panes
        for i in range(4):
            for j, z in enumerate((low, low + (high - low) * 0.36 + 0.075, low + (high - low) * 0.70 + 0.075)):
                x = -wide / 2 + wide / 4 * i
                h = 0.13 + 0.05 * math.sin(i * 2.1 + j)
                n = 9
                outline = [(0.03, 0.0)] + [(0.03 + (wide / 4 - 0.06) * k / n, h * (1.15 - 0.75 * math.sin(math.pi * k / n))) for k in range(n + 1)] + [(wide / 4 - 0.03, 0.0)]
                p.add(put(slab(outline, 0.050), (x, -0.045, z)), 'snow', smooth=60)
    with p.one():
        rod(p, (-wide / 2 - 0.95, -0.52, high + 0.52), (wide / 2 + 0.95, -0.52, high + 0.52), 0.050, 'brass', 10)
        for s in (1, -1):
            p.add(put(ball(0.110, n=14, m=10), (s * (wide / 2 + 1.0), -0.52, high + 0.52)), 'brass', smooth=80)
            rod(p, (s * (wide / 2 + 0.35), 0.0, high + 0.52), (s * (wide / 2 + 0.35), -0.52, high + 0.52), 0.030, 'brass', 8)
    for s in (1, -1):
        with p.one():
            top, tie, foot = high + 0.50, low + 0.55, 1.50

            def cloth(u, v, s=s):
                z = top + (foot - top) * v
                pinch = between(0.0, 0.62, v) * (1 - 0.62 * between(0.62, 1.0, v)) if True else 0
                outer, inner = wide / 2 + 0.95, 0.35 + (wide / 2 + 0.30 - 0.35) * between(0.0, 0.66, v) - 0.42 * between(0.66, 1.0, v)
                x = outer + (inner - outer) * u
                deep = (0.090 + 0.020 * math.sin(9 * v)) * (1 - 0.45 * pinch)
                return Vector((s * x, -0.52 - deep * math.sin(u * math.pi * 11 + 0.6 * math.sin(3 * v)) - 0.05 * pinch, z + 0.05 * math.sin(u * 5) * v))
            us, vs = spread(0, 1, 56), spread(0, 1, 13)
            p.add(shell(cloth, us if s < 0 else list(reversed(us)), list(reversed(vs)), 0.020), 'drape', smooth=70)
            a, b = cloth(0.02, 0.63), cloth(0.98, 0.63)
            p.add(tube([a + Vector((0, 0.10, 0.12)), a + Vector((0, -0.16, 0.05)), (a + b) / 2 + Vector((0, -0.24, -0.04)), b + Vector((0, -0.16, 0.0)), b + Vector((0, 0.10, 0.06))], 0.045, 8), 'cord', smooth=80)
            t = (a + b) / 2 + Vector((0, -0.28, -0.04))
            p.add(put(lathe([(0.0005, 0), (0.095, 0.0), (0.075, 0.24), (0.030, 0.30), (0.050, 0.345), (0.030, 0.39), (0.0005, 0.40)], 12, wave=lambda q: 1 + 0.08 * math.sin(12 * q)), (t.x, t.y, t.z - 0.40)), 'cord', smooth=50)


def pictures(p):
    """Two pictures that hang by one another."""
    for x, z, w, h, sheet, stuff, lean in ((-0.72, 0.55, 1.10, 1.10, 'ship', 'mahogany', -2.5), (0.72, 0.30, 1.24, 1.24, 'ancestor', 'gold', 1.6)):
        with p.one(), p.at((x, 0, z), (0, lean, 0)):
            p.add(pictured((0, -0.055, 0), w, h), sheet, open_=True, smooth=30)
            t = 0.130
            for s in (1, -1):
                p.add(put(box(t, 0.110, h + 2 * t), (s * (w / 2 + t / 2), -0.055, -t)), stuff, bevel=0.026, smooth=40)
                p.add(put(box(w, 0.110, t), (0, -0.055, h if s > 0 else -t)), stuff, bevel=0.026, smooth=40)
            p.add(tube([(-w * 0.36, -0.010, h + t), (0, -0.020, h + 0.50), (w * 0.36, -0.010, h + t)], 0.008, 5), 'cord', smooth=80)
            p.add(put(ball(0.030, n=10, m=7), (0, -0.030, h + 0.50)), 'brass', smooth=80)


# ---- the floor

RUG = (5.5, 4.0)


def rug(p):
    """Its short half is 4 blocks, its long 5.5."""
    import bmesh
    a, b = RUG
    with p.one():
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        n, rows = 72, []
        for q, z in ((0.0, 0.020), (0.5, 0.020), (0.985, 0.020), (1.0, 0.012), (1.002, 0.0)):
            row = []
            for i in range(n):
                t = 2 * math.pi * i / n
                x, y = q * a * math.cos(t), q * b * math.sin(t)
                v = bm.verts.new((x, y, z))
                v[own] = (0.5 + min(q, 1.0) * 0.5 * math.cos(t), 0.5 + min(q, 1.0) * 0.5 * math.sin(t), 0)
                row.append(v)
            rows.append(row)
        for low, high in zip(rows, rows[1:]):
            for i in range(n):
                bm.faces.new((low[i], high[i], high[(i + 1) % n], low[(i + 1) % n]))
        bmesh.ops.remove_doubles(bm, verts=rows[0], dist=1e-3)
        p.add(bm, 'rugged', open_=True, smooth=60)
    with p.one():
        rng = random.Random(8)
        for s in (1, -1):
            for i in range(46):
                t = math.radians(-34 + 68 * i / 45) + (0 if s > 0 else math.pi)
                root = Vector((a * math.cos(t), b * math.sin(t), 0.012))
                out = Vector((math.cos(t) / a, math.sin(t) / b, 0)).normalized()
                side = Vector((-out.y, out.x, 0))
                tip = root + out * (0.24 + 0.06 * rng.random()) + side * 0.10 * (rng.random() - 0.5)
                tip.z = 0.006
                p.add(tube([root - out * 0.02, (root + tip) / 2 + Vector((0, 0, 0.012)), tip], [0.018, 0.024, 0.006], 5, flat=0.5), 'fringe', smooth=80)


def floorboards(p):
    """What it all stands on, cut out of the house, with the wall's back. A shader draws the boards: it is not baked."""
    p.add(put(box(26.0, 15.95, 0.500), (0, -0.275, -0.500)), 'oak', smooth=30)
    p.add(put(box(26.0, 0.10, 9.180), (0, -8.20, 0)), 'oak', smooth=30)
    for s in (1, -1):
        p.add(put(box(0.05, 0.80, 9.180), (s * 12.975, -7.80, 0)), 'oak', smooth=30)
    p.add(put(box(26.0, 0.80, 0.06), (0, -7.80, 9.150)), 'oak', smooth=30)


# ---- the tree and what lies under it

def tree(p):
    rng = random.Random(24)
    with p.one():
        turned(p, (0, 0, 0), [(0.62, 0), (0.66, 0.06), (0.60, 0.16), (0.44, 0.46), (0.48, 0.52), (0.44, 0.58), (0.30, 0.56), (0.0005, 0.50)], 'chestBlue', n=22)
        for z, r in ((0.10, 0.655), (0.50, 0.475)):
            p.add(put(cup([(r - 0.01, 0.0), (r + 0.012, 0.010), (r + 0.012, 0.045), (r - 0.01, 0.055)], 26), (0, 0, z)), 'brass', smooth=60)
        turned(p, (0, 0, 0.40), [(0.170, 0), (0.150, 1.2), (0.080, 4.6), (0.020, 6.6)], 'bark', n=12)
    tips = []

    def bough(root, way, long, wide, droop):
        """A flat spray of needles along a branch."""
        way = way.normalized()
        side = way.cross(Vector((0, 0, 1))).normalized()
        count = 5
        line = [root + way * long * t + Vector((0, 0, -droop * long * t * t + 0.10 * long * t)) for t in spread(0, 1, count)]
        for s in (1, -1):
            for i in range(count - 1):
                a = line[i]
                t = i / (count - 1)
                reach = wide * (0.55 + 0.75 * math.sin(math.pi * min(1, 0.16 + t * 0.86))) * (1.02 - 0.55 * t)
                tip = a + side * s * reach + way * reach * 0.72 + Vector((0, 0, -0.16 * reach + 0.05 * rng.random()))
                leaf(p, a, tip, reach * 0.46)
        leaf(p, line[-2], line[-1] + way * wide * 0.36, wide * 0.34)
        for t in (0.35, 0.75):
            a = line[int(t * (count - 1))]
            leaf(p, a, a + way * wide * 0.70 + Vector((0, 0, 0.42 * wide)), wide * 0.38)
        return line
    with p.one():
        for level in range(11):
            t = level / 10
            z = 1.36 + 5.00 * t ** 0.94
            long = 2.60 * (1 - t) ** 0.86 + 0.24
            n = max(5, int(round(13 - 7 * t)))
            for i in range(n):
                a = 2 * math.pi * (i + 0.5 * (level % 2) + 0.24 * rng.random()) / n
                way = Vector((math.cos(a), math.sin(a), -0.16 + 0.42 * t))
                line = bough(Vector((0.06 * math.cos(a), 0.06 * math.sin(a), z)), way, long * (0.92 + 0.14 * rng.random()), 0.44 + 0.30 * (1 - t), 0.22)
                tips.append((level, i, a, line))
        for i in range(6):
            a = math.pi / 3 * i
            leaf(p, Vector((0, 0, 6.35)), Vector((0.20 * math.cos(a), 0.20 * math.sin(a), 6.92)), 0.10)
    with p.one():
        dyes = ('ballRed', 'ballGold', 'ballBlue', 'ballRed', 'mother', 'ballGold')
        for level, i, a, line in tips:
            end = line[-2]
            if (i + level) % 3 == 0 and level < 10:
                r = 0.150 - 0.006 * level
                at = end + Vector((0, 0, -r - 0.10))
                p.add(put(ball(r, n=16, m=12), at), dyes[(i * 2 + level) % 6], smooth=80)
                p.add(put(lathe([(r * 0.26, 0), (r * 0.26, r * 0.22), (r * 0.10, r * 0.30), (0.0005, r * 0.32)], 8), at + Vector((0, 0, r * 0.94))), 'brass', smooth=60)
            elif (i + level) % 3 == 1:
                at = line[-2] + Vector((0, 0, 0.03))
                p.add(put(lathe([(0.060, 0), (0.066, 0.012), (0.036, 0.024), (0.0005, 0.024)], 10), at), 'brass', smooth=60)
                p.add(put(lathe([(0.026, 0), (0.026, 0.190), (0.0005, 0.196)], 8), at + Vector((0, 0, 0.016))), 'candle', smooth=60)
                p.add(put(lathe([(0.0005, 0), (0.026, 0.030), (0.022, 0.060), (0.0005, 0.120)], 8), at + Vector((0, 0, 0.212))), 'flame', smooth=80)
    with p.one():
        # a string of beads round it, sagging from bough to bough
        turns, count = 5.4, 230
        for i in range(count):
            t = i / (count - 1)
            a = 2 * math.pi * turns * t
            z = 1.62 + 4.6 * t
            r = 2.32 * (1 - t) ** 0.86 + 0.24
            sag = 0.10 * abs(math.sin(a * 3.0)) * (1 - 0.6 * t)
            p.add(put(ball(0.034, n=5, m=4), (r * math.cos(a), r * math.sin(a), z - sag)), 'ballRed' if i % 4 else 'ballGold', smooth=80)
    with p.one():
        for turn in (0, 90):
            p.add(put(slab([(0.40 * math.cos(math.radians(90 + 36 * k)) * (1 if k % 2 == 0 else 0.44), 0.40 * math.sin(math.radians(90 + 36 * k)) * (1 if k % 2 == 0 else 0.44)) for k in range(10)], 0.050), (0, 0, 7.10), (0, 0, turn)), 'flame' if turn == 0 else 'gold', smooth=30)


def leaf(p, a, b, wide):
    """A spray of needles: a flat pointed blade with a toothed edge."""
    import bmesh
    a, b = Vector(a), Vector(b)
    ahead = b - a
    side = ahead.cross(Vector((0, 0, 1)))
    side = side.normalized() if side.length > 1e-4 else Vector((1, 0, 0))
    up = side.cross(ahead).normalized()
    bm = bmesh.new()
    teeth = 3
    left, right = [], []
    for i in range(teeth):
        t0, t1 = i / teeth, (i + 0.86) / teeth
        w0, w1 = wide * (0.20 + 0.10 * (1 - t0)), wide * (1.0 - 0.72 * t0)
        for s, row in ((1, left), (-1, right)):
            row.append(a + ahead * t0 + side * s * w0 * 0.5)
            row.append(a + ahead * min(1, t1 + 0.12) + side * s * w1 * 0.5 - up * 0.10 * wide)
    ridge = [bm.verts.new(a + ahead * (i / (2 * teeth)) + up * 0.12 * wide) for i in range(2 * teeth)]
    tip = bm.verts.new(b)
    for row, turn in ((left, False), (right, True)):
        edge = [bm.verts.new(q) for q in row]
        for i in range(len(edge) - 1):
            f = (ridge[i], ridge[i + 1], edge[i + 1], edge[i])
            bm.faces.new(f if not turn else tuple(reversed(f)))
        f = (ridge[-1], tip, edge[-1])
        bm.faces.new(f if not turn else tuple(reversed(f)))
    p.add(bm, 'needles', open_=True, smooth=80)


def bow(p, at, r, stuff, turn=0.0):
    x, y, z = at
    with p.at(at, (0, 0, turn)):
        for s in (1, -1):
            loop = [(0, 0, 0.02), (s * r * 0.55, -0.10 * r, r * 0.42), (s * r * 1.05, 0, r * 0.46), (s * r * 1.10, 0.06 * r, r * 0.12), (s * r * 0.55, 0.08 * r, 0.03 * r), (0, 0, 0.02)]
            p.add(tube([Vector(q) for q in loop], [r * 0.10, r * 0.26, r * 0.28, r * 0.26, r * 0.22, r * 0.10], 6, flat=0.12), stuff, smooth=70)
            p.add(tube([(0, 0, 0.02), (s * r * 0.5, -r * 0.55, 0.012), (s * r * 0.85, -r * 1.05, 0.014)], [r * 0.12, r * 0.20, r * 0.18], 4, flat=0.10), stuff, smooth=60)
        p.add(put(ball(r * 0.17, r * 0.15, r * 0.14, 10, 7), (0, 0, r * 0.12)), stuff, smooth=80)


def gift(p, at, size, turn, wrap, band):
    x, y, z = size
    with p.one(), p.at(at, (0, 0, turn)):
        p.add(box(x, y, z), wrap, bevel=0.020, smooth=30)
        w = 0.13 * min(x, y) + 0.05
        p.add(put(box(x + 0.012, w, z + 0.006), (0, 0, 0)), band, bevel=0.004, smooth=30)
        p.add(put(box(w, y + 0.012, z + 0.008), (0, 0, 0)), band, bevel=0.004, smooth=30)
        bow(p, (0, 0, z + 0.004), 0.32 * min(x, y) + 0.06, band, 20)


def gifts(p):
    gift(p, (0.0, 0.0, 0), (1.30, 1.05, 0.72), 12, 'wrapGreen', 'ribbon')
    gift(p, (-0.10, 0.05, 0.72), (0.78, 0.70, 0.46), -16, 'wrapStripe', 'ribbonGold')
    gift(p, (1.10, -0.55, 0), (0.80, 0.80, 0.80), 34, 'wrapBlue', 'ribbonGold')
    gift(p, (-1.02, -0.62, 0), (0.92, 0.56, 0.34), -28, 'wrapStripe', 'ribbon')
    with p.one():
        # a cracker, and a candy stick
        with p.at((0.20, -1.02, 0.115), (0, 90, 14)):
            p.add(lathe([(0.115, -0.46), (0.100, -0.40), (0.034, -0.28), (0.110, -0.24), (0.115, 0), (0.110, 0.24), (0.034, 0.28), (0.100, 0.40), (0.115, 0.46)], 16), 'ribbonGold', smooth=50)
        hook = [(0, 0, 0), (0, 0, 0.42), (0.03, 0, 0.56), (0.11, 0, 0.64), (0.20, 0, 0.60), (0.24, 0, 0.50)]
        with p.at((0.62, -0.98, 0.050), (-90, 0, 70)):
            for i, (a, b) in enumerate(zip(hook, hook[1:])):
                for k in range(3 if i == 0 else 1):
                    m = 3 if i == 0 else 1
                    q0, q1 = Vector(a).lerp(Vector(b), k / m), Vector(a).lerp(Vector(b), (k + 1) / m)
                    p.add(tube([q0, q1], 0.042, 9), 'ribbon' if (i + k) % 2 else 'milk', smooth=70)


# ---- the toys' home, and the lamp

def chest(p):
    """The toy chest: 4.2 wide, its lid open against the wall."""
    w, d, h, t = 4.20, 2.20, 1.90, 0.130
    with p.one():
        for s in (1, -1):
            p.add(put(box(t, d, h - 0.20), (s * (w - t) / 2, 0, 0.20)), 'chestBlue', bevel=0.018, smooth=30)
            p.add(put(box(w, t, h - 0.20), (0, s * (d - t) / 2, 0.20)), 'chestBlue', bevel=0.018, smooth=30)
        p.add(put(box(w - 0.1, d - 0.1, 0.10), (0, 0, 0.20)), 'oak', smooth=30)
        p.add(put(box(w - 0.22, d - 0.22, 0.05), (0, 0, 1.12)), 'dark', smooth=30)
        p.add(put(box(w + 0.18, d + 0.18, 0.22), (0, 0, 0.0)), 'mahogany', bevel=0.030, smooth=30)
        for s in (1, -1):
            p.add(put(box(w + 0.10, 0.10, 0.13), (0, s * d / 2, h - 0.13)), 'mahogany', bevel=0.018, smooth=30)
            p.add(put(box(0.10, d + 0.10, 0.13), (s * w / 2, 0, h - 0.13)), 'mahogany', bevel=0.018, smooth=30)
        for sx in (1, -1):
            for sy in (1, -1):
                p.add(put(box(0.30, 0.30, 0.34), (sx * (w / 2 - 0.10), sy * (d / 2 - 0.10), 0.18)), 'brass', bevel=0.020, smooth=30)
    with p.one():
        p.add(put(letters('T O Y S', 0.66, 0.040), (0, -d / 2 - 0.004, 1.06)), 'yellow', smooth=30, bevel=0.006)
        for x in (-1.72, 1.72):
            star(p, (x, -d / 2 - 0.014, 1.06), 0.26, 'yellow', (0, 0, 0), 0.030)
        for s in (1, -1):
            p.add(tube([(s * w / 2, -0.30, 1.36), (s * (w / 2 + 0.12), -0.28, 1.22), (s * (w / 2 + 0.14), 0, 1.16), (s * (w / 2 + 0.12), 0.28, 1.22), (s * w / 2, 0.30, 1.36)], 0.045, 8), 'brass', smooth=80)
    with p.one(), p.at((0, d / 2 + 0.02, h), (74, 0, 0)):
        # the lid, thrown back: its curved upper side to the wall
        def top(u, v):
            y = (v - 0.5) * (d + 0.14)
            return Vector(((u - 0.5) * (w + 0.14), y + (d + 0.14) / 2, 0.34 - 0.24 * (2 * v - 1) ** 2))
        p.add(shell(top, (0, 1), spread(0, 1, 13), 0.10), 'chestBlue', smooth=50)
        for s in (1, -1):
            outline = [((v - 0.5) * (d + 0.14), 0.30 - 0.24 * (2 * v - 1) ** 2) for v in spread(0, 1, 13)]
            outline = [(-d / 2 - 0.07, 0.0)] + outline + [(d / 2 + 0.07, 0.0)]
            p.add(put(slab(outline, 0.10), (s * w / 2, (d + 0.14) / 2, 0), (0, 0, 90)), 'chestBlue', smooth=40)
        for x in (-1.2, 1.2):
            p.add(shell(lambda u, v, x=x: top(0.5 + (x + (u - 0.5) * 0.24) / (w + 0.14), v) + Vector((0, 0, 0.016)), (0, 1), spread(0, 1, 13), 0.03), 'brass', smooth=50)
    # what looks out of it
    with p.one():
        turned(p, (-1.25, 0.05, 1.30), [(0.56, 0.0), (0.60, 0.02), (0.60, 0.10), (0.56, 0.12), (0.56, 0.66), (0.60, 0.68), (0.60, 0.76), (0.55, 0.78), (0.0005, 0.77)], 'red', (14, -12, 0), 26)
        with p.at((-1.25, 0.05, 1.30), (14, -12, 0)):
            p.add(put(cup([(0.548, 0.784), (0.0006, 0.786)], 26), (0, 0, 0)), 'wool', smooth=60)
            for i in range(8):
                a, b = 2 * math.pi * i / 8, 2 * math.pi * (i + 0.5) / 8
                for q0, q1, z0, z1 in ((a, b, 0.13, 0.66), (b, a + 2 * math.pi / 8, 0.66, 0.13)):
                    p.add(tube([(0.575 * math.cos(q0), 0.575 * math.sin(q0), z0), (0.590 * math.cos((q0 + q1) / 2), 0.590 * math.sin((q0 + q1) / 2), (z0 + z1) / 2), (0.575 * math.cos(q1), 0.575 * math.sin(q1), z1)], 0.016, 5), 'gold', smooth=80)
    lettered(p, (0.05, 0.42, 1.55), 0.74, (12, 18, 26), 'green', 'ABCD')
    lettered(p, (-0.32, -0.52, 1.44), 0.62, (-14, 10, -18), 'red', 'EFGH')
    with p.one():
        # a ball, a wooden sword, a trumpet
        p.add(put(ball(0.52, n=26, m=18), (1.05, 0.10, 1.72)), 'yellow', smooth=80)
        for z in (-0.10, 0.10):
            r = math.sqrt(0.52 ** 2 - z * z) + 0.003
            p.add(put(cup([(r - 0.002 * 1, z - 0.045), (r + 0.004, z), (r - 0.002, z + 0.045)], 26), (1.05, 0.10, 1.72), (24, 20, 0)), 'blue', smooth=80)
        with p.at((1.72, -0.30, 1.20), (-10, 16, 8)):
            p.add(put(slab([(-0.08, 0), (0.08, 0), (0.075, 1.30), (0.0, 1.46), (-0.075, 1.30)], 0.045), (0, 0, 0.42)), 'beech', bevel=0.010, smooth=30)
            p.add(put(box(0.52, 0.10, 0.10), (0, 0, 0.34)), 'red', bevel=0.016, smooth=30)
            turned(p, (0, 0, 0.0), [(0.05, 0), (0.05, 0.36)], 'leather', n=8)
        with p.at((0.62, -0.62, 1.42), (30, 34, 0)):
            turned(p, (0, 0, 0), [(0.030, 0), (0.030, 0.72), (0.050, 0.86), (0.110, 0.98), (0.200, 1.06), (0.210, 1.07), (0.180, 1.055), (0.060, 0.90), (0.0005, 0.86)], 'brass', n=18)
            p.add(tube([(0.0, -0.03, 0.18), (0.0, -0.16, 0.22), (0.0, -0.18, 0.46), (0.0, -0.10, 0.60), (0.0, -0.03, 0.58)], 0.024, 7), 'brass', smooth=80)


def lamp(p):
    """A stool with a table lamp on it, a mug of milk and a gingerbread man who is still whole."""
    high = 1.55
    with p.one():
        turned(p, (0, 0, high - 0.16), [(0.86, 0), (0.94, 0.03), (0.95, 0.10), (0.90, 0.16), (0.0005, 0.16)], 'mahogany', n=34)
        for i in range(3):
            a = math.radians(90 + 120 * i)
            b, c = Vector((0.52 * math.cos(a), 0.52 * math.sin(a), high - 0.16)), Vector((0.80 * math.cos(a), 0.80 * math.sin(a), 0))
            p.add(tube([c, c.lerp(b, 0.10), c.lerp(b, 0.16), c.lerp(b, 0.42), c.lerp(b, 0.48), c.lerp(b, 0.54), c.lerp(b, 0.84), b], [0.055, 0.060, 0.085, 0.100, 0.125, 0.100, 0.085, 0.075], 12), 'mahogany', smooth=60)
        for i in range(3):
            a, b = math.radians(90 + 120 * i), math.radians(210 + 120 * i)
            rod(p, (0.665 * math.cos(a), 0.665 * math.sin(a), 0.66), (0.665 * math.cos(b), 0.665 * math.sin(b), 0.66), 0.036, 'mahogany', 8)
    with p.one():
        z = high
        turned(p, (0.10, 0.16, z), curved([(0.44, 0.0), (0.44, 0.0), (0.45, 0.05), (0.40, 0.09), (0.18, 0.13), (0.09, 0.22), (0.12, 0.34), (0.26, 0.56), (0.30, 0.78), (0.22, 1.00), (0.09, 1.14), (0.07, 1.22), (0.12, 1.26), (0.07, 1.30), (0.05, 1.62)], 4), 'china', n=26, smooth=70)
        for q in (0.075, 1.255):
            p.add(put(cup([(0.42 if q < 0.5 else 0.10, q - 0.02), (0.445 if q < 0.5 else 0.135, q), (0.40 if q < 0.5 else 0.10, q + 0.02)], 26), (0.10, 0.16, z)), 'brass', smooth=70)
        p.add(put(ball(0.150, 0.150, 0.180, 16, 12), (0.10, 0.16, z + 1.76)), 'flame', smooth=80)
    with p.one(), p.at((0.10, 0.16, high + 1.42)):
        pleat = lambda q: 1 + 0.022 * math.sin(28 * q)
        p.add(cup([(1.04, 0.0), (0.86, 0.44), (0.62, 0.96)], 112, pleat), 'shade', smooth=40, open_=True)
        p.add(cup([(0.60, 0.96), (0.84, 0.44), (1.02, 0.0)], 112, pleat), 'shade', smooth=40, open_=True)
        for r, q in ((1.04, 0.0), (0.62, 0.96)):
            p.add(tube([(r * math.cos(a), r * math.sin(a), q) for a in spread(0, 2 * math.pi, 37)], 0.030, 7), 'cord', smooth=80)
        for i in range(30):
            a = 2 * math.pi * i / 30
            p.add(put(ball(0.030, 0.030, 0.060, 6, 5), (1.04 * math.cos(a), 1.04 * math.sin(a), -0.080)), 'cord', smooth=80)
        rod(p, (0.62, 0, 0.90), (-0.62, 0, 0.90), 0.014, 'brass', 6)
        rod(p, (0, 0, 0.30), (0, 0, 1.06), 0.018, 'brass', 7)
        turned(p, (0, 0, 1.02), [(0.050, 0), (0.030, 0.030), (0.052, 0.080), (0.0005, 0.130)], 'brass', n=12)
    with p.one():
        turned(p, (-0.52, -0.42, high), [(0.150, 0), (0.165, 0.02), (0.170, 0.32), (0.162, 0.335), (0.150, 0.32), (0.150, 0.27), (0.0005, 0.27)], 'red', n=20)
        turned(p, (-0.52, -0.42, high + 0.268), [(0.149, 0), (0.0005, 0.004)], 'milk', n=20)
        p.add(tube([(-0.68, -0.45, high + 0.27), (-0.79, -0.47, high + 0.24), (-0.80, -0.47, high + 0.13), (-0.68, -0.45, high + 0.08)], 0.026, 7), 'red', smooth=80)
        man = [(0.0, -0.02), (0.075, -0.20), (0.150, -0.20), (0.130, 0.0), (0.100, 0.09), (0.190, 0.06), (0.200, 0.13), (0.070, 0.18), (0.090, 0.27), (0.045, 0.33), (-0.045, 0.33), (-0.090, 0.27), (-0.070, 0.18), (-0.200, 0.13), (-0.190, 0.06), (-0.100, 0.09), (-0.130, 0.0), (-0.150, -0.20), (-0.075, -0.20)]
        with p.at((0.24, -0.62, high + 0.030), (-90, 0, -28)):
            p.add(slab(man, 0.040), 'rind', bevel=0.010, smooth=50)
            for x, q in ((0.03, 0.27), (-0.03, 0.27), (0, 0.13), (0, 0.06)):
                p.add(put(ball(0.012, n=8, m=6), (x, -0.024, q)), 'milk', smooth=80)


# ---- the teddy

def teddy(p):
    """Sits with its back to the wall: it has seen worse."""
    coat, pale = (0.330, 0.170, 0.075), (0.560, 0.380, 0.220)

    def coloured(p_, n):
        return lerp(coat, tuple(0.66 * v for v in coat), between(0.2, -0.9, n.z) * 0.6)
    with p.one():
        trunk = [put(ball(0.86, 0.74, 0.92, 28, 20), (0, 0.06, 0.92)), put(ball(0.62, 0.56, 0.62, 24, 16), (0, 0.02, 1.62))]
        for s in (1, -1):
            trunk.append(put(ball(0.36, 0.74, 0.35, 20, 14), (s * 0.60, -0.72, 0.36), (0, 0, s * 20)))
            trunk.append(put(ball(0.36, 0.26, 0.42, 20, 14), (s * 0.80, -1.34, 0.42), (12, 0, s * 20)))
            trunk.append(put(ball(0.27, 0.27, 0.56, 18, 14), (s * 0.80, -0.22, 1.42), (18, s * 34, 0)))
            trunk.append(put(ball(0.25, 0.27, 0.28, 18, 14), (s * 0.98, -0.46, 1.02), (30, s * 20, 0)))
        skin, _ = flesh(trunk, 0.055, 6, 5200)
        p.add(paint(skin, coloured), 'toffee', smooth=180)
        for s in (1, -1):
            with p.at((s * 0.885, -1.575, 0.44), (102, 0, s * 20)):
                turned(p, (0, 0, 0), [(0.255, -0.03), (0.25, 0.010), (0.0005, 0.030)], 'sole', n=20)
        # a patch, sewn on in a hurry
        with p.at((0.36, -0.605, 1.12), (0, 0, 22)):
            p.add(put(box(0.34, 0.05, 0.36), (0, 0, -0.18), (-6, 10, 0)), 'wrapStripe', bevel=0.012, smooth=30)
            for i in range(5):
                q = -0.15 + 0.075 * i
                for a, b in (((q, -0.034, 0.155), (q, -0.030, 0.235)), ((q, -0.034, -0.155), (q, -0.030, -0.235)), ((-0.145, -0.034, q), (-0.225, -0.030, q)), ((0.145, -0.034, q), (0.225, -0.030, q))):
                    rod(p, a, b, 0.010, 'stitch', 4)
    with p.one(), p.at((0, -0.04, 1.96), (8, -6, 12)):
        skull = [put(ball(0.70, 0.62, 0.62, 28, 20), (0, 0, 0.50)), put(ball(0.46, 0.40, 0.36, 22, 14), (0, -0.36, 0.34))]
        for s in (1, -1):
            skull.append(put(ball(0.25, 0.14, 0.25, 18, 12), (s * 0.54, 0.04, 1.02), (0, s * 30, 0)))
        skin, _ = flesh(skull, 0.050, 5, 3000)
        p.add(paint(skin, coloured), 'toffee', smooth=180)
        snout, _ = flesh([put(ball(0.345, 0.250, 0.265, 20, 14), (0, -0.580, 0.32))], 0.045, 3, 500)
        p.add(paint(snout, lambda q, n: pale), 'toffee', smooth=180)
        for s in (1, -1):
            p.add(put(ball(0.165, 0.050, 0.165, 16, 10), (s * 0.545, -0.082, 1.02), (0, s * 30, 0)), 'sole', smooth=80)
            p.add(put(lathe([(0.082, 0), (0.092, 0.020), (0.082, 0.042), (0.060, 0.032), (0.0005, 0.030)], 16), (s * 0.255, -0.555, 0.640), (96, 0, s * 20)), 'bead', smooth=60)
        p.add(put(ball(0.115, 0.070, 0.085, 14, 10), (0, -0.800, 0.430)), 'bead', smooth=80)
        p.add(tube([(0, -0.838, 0.36), (0, -0.838, 0.25)], 0.014, 6), 'stitch', smooth=80)
        for s in (1, -1):
            p.add(tube([(0, -0.838, 0.25), (s * 0.080, -0.822, 0.205), (s * 0.160, -0.780, 0.225)], 0.014, 6), 'stitch', smooth=80)
    with p.one():
        p.add(tube([(0.50 * math.cos(a), -0.02 + 0.45 * math.sin(a), 1.98 + 0.02 * math.sin(2 * a)) for a in spread(0, 2 * math.pi, 29)], 0.070, 8), 'ribbon', smooth=80)
        with p.at((0.04, -0.500, 1.93), (76, 0, 4)):
            bow(p, (0, 0, 0), 0.44, 'ribbon')


# ---- the cat's side

def cushion(p):
    """Pressed in where the cat lies."""
    import bmesh
    with p.one():
        a, n, m = 1.86, 48, 12

        def skin(t, v):
            c, s = math.cos(t), math.sin(t)
            q = math.cos(v)
            k = abs(q) ** 0.55
            r = 1 + 0.045 * math.cos(4 * t + math.pi)
            x = a * k * r * math.copysign(abs(c) ** 0.55, c)
            y = a * 0.94 * k * r * math.copysign(abs(s) ** 0.55, s)
            up = 0.30 * math.copysign(abs(math.sin(v)) ** 0.8, math.sin(v))
            dent = 0.20 * between(1.65, 0.7, math.hypot(x, y)) if v > 0 else 0
            wrinkle = 0.014 * math.sin(9 * t) * between(0.9, 1.6, math.hypot(x, y))
            return Vector((x, y, max(0.0, 0.34 + (up if v > 0 else up * 1.2) - dent + wrinkle)))
        loops = [[skin(2 * math.pi * i / n, v) for i in range(n)] for v in spread(-math.pi / 2 + 0.06, math.pi / 2 - 0.06, m * 2)]
        p.add(rings(loops), 'velvet', smooth=80)
        edge = [skin(2 * math.pi * i / 64, 0.0) for i in range(65)]
        p.add(tube(edge, 0.034, 7), 'cord', smooth=80)
        for i in range(4):
            t = math.pi / 4 + math.pi / 2 * i
            q = skin(t, 0.0)
            out = Vector((math.cos(t), math.sin(t), 0))
            p.add(put(lathe([(0.0005, 0), (0.085, 0.0), (0.065, 0.22), (0.030, 0.27), (0.050, 0.31), (0.030, 0.35), (0.0005, 0.36)], 10), q + out * 0.36 + Vector((0, 0, -0.26)), (0, -62, math.degrees(t))), 'cord', smooth=50)


def yarn(p):
    """A ball of wool, its thread gone for a walk."""
    r = 0.42
    with p.one():
        p.add(put(ball(r * 0.94, n=20, m=14), (0, 0, r)), 'yarn', smooth=80)
        rng = random.Random(6)
        for k in range(8):
            turn = (rng.random() * 180, rng.random() * 180, rng.random() * 180)
            for j in range(-2, 3):
                h = j * 0.050
                q = math.sqrt((r * 0.955) ** 2 - h * h)
                with p.at((0, 0, r), turn):
                    p.add(tube([(q * math.cos(a), q * math.sin(a), h) for a in spread(0, 2 * math.pi, 17)], 0.028, 4), 'yarn', smooth=80)
        way = [(0.30, -0.20, 0.10), (0.50, -0.36, 0.024), (0.86, -0.30, 0.020), (1.10, -0.02, 0.020), (0.96, 0.30, 0.020), (0.66, 0.24, 0.022), (0.74, -0.08, 0.040), (1.20, -0.40, 0.020), (1.62, -0.50, 0.020), (1.96, -0.20, 0.018)]
        fine = []
        for i in range(len(way) - 1):
            a, b, c, d = (Vector(way[max(0, min(len(way) - 1, i + k))]) for k in (-1, 0, 1, 2))
            for j in range(4):
                t = j / 4
                fine.append(0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
        p.add(tube(fine, 0.022, 6), 'yarn', smooth=80)
    with p.one():
        for s in (1, -1):
            a, b = Vector((s * 0.55, 0.42, 0.90)), Vector((-s * 0.36, -0.20, 0.22))
            p.add(tube([b, a], [0.020, 0.026], 8), 'beech', smooth=80)
            p.add(put(ball(0.060, n=12, m=8), a), 'red', smooth=80)


ALL = {'floorboards': floorboards, 'skirting': skirting, 'burrow': burrow, 'papered': papered, 'window': window, 'pictures': pictures, 'rug': rug, 'tree': tree, 'gifts': gifts, 'chest': chest, 'lamp': lamp,
       'teddy': teddy, 'cushion': cushion, 'yarn': yarn}
RES = {'papered': 1024, 'window': 1024, 'pictures': 1024, 'rug': 2048, 'tree': 1024, 'chest': 1024, 'lamp': 1024, 'teddy': 1024, 'cushion': 512, 'yarn': 256, 'gifts': 512, 'skirting': 256, 'burrow': 512}
UNBAKED = {'floorboards'}
FACES = {'teddy': 9000, 'lamp': 7000}
