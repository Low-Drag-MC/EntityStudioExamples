"""What stands round the machine: the booth, the shelf of prizes, the pig that changes toys into coins, two cabinets, sweets."""
import math
import os
import random

import bmesh
import bpy
from mathutils import Matrix, Vector

from joinery import G, TAU, ball, block, cut, disc, hoop, lathe, rod, round_loop, sheet, split, turned_square
from kit import ball as egg, dye, place, put, rings, slab, tube
from machine import turned_box

GROUND, HIGH, BACK, SIDE, FRONT, EDGE = 0.06, 4.6, -1.6, 4.0, 1.4, 4.4

dye('oak', (0.330, 0.150, 0.062), vein=(0.20, 0.080, 0.030), edge=(0.55, 0.32, 0.16), dirt=(0.07, 0.03, 0.014), rough=0.42, kind='wood', bump=0.07, scale=0.9)
dye('vinyl', (0.300, 0.020, 0.090), vein=(0.24, 0.014, 0.070), edge=(0.52, 0.10, 0.22), dirt=(0.06, 0.003, 0.018), rough=0.38, bump=0.10, wear=0.3)
dye('brass', (0.780, 0.500, 0.180), vein=(0.66, 0.39, 0.12), edge=(0.98, 0.78, 0.42), dirt=(0.20, 0.10, 0.03), rough=0.22, metal=1.0, bump=0.03)
dye('planks', (0.036, 0.070, 0.140), vein=(0.026, 0.05, 0.10), edge=(0.20, 0.27, 0.36), dirt=(0.010, 0.018, 0.035), rough=0.6, kind='wood', bump=0.12, scale=0.8)
dye('beam', (0.750, 0.560, 0.330), vein=(0.60, 0.41, 0.22), edge=(0.90, 0.74, 0.50), dirt=(0.25, 0.16, 0.08), rough=0.6, kind='wood', bump=0.10, scale=0.8)
dye('awningRed', (0.700, 0.040, 0.045), edge=(0.85, 0.22, 0.20), dirt=(0.16, 0.008, 0.008), rough=0.85, bump=0.12, kind='cloth')
dye('awningWhite', (0.880, 0.780, 0.620), edge=(0.96, 0.90, 0.78), dirt=(0.36, 0.28, 0.18), rough=0.85, bump=0.12, kind='cloth')
dye('letter', (1.0, 0.700, 0.300), kind='glow', glow=0.85, rough=0.35, clear=True)
dye('prizes', (0.5, 0.5, 0.5), kind='paper', sheet='prizes', rough=0.3, bump=0.0, glow=0.35)
dye('shelves', (0.5, 0.5, 0.5), kind='paper', sheet='shelves', rough=0.6, bump=0.02)
dye('pig', (0.880, 0.270, 0.360), vein=(0.80, 0.215, 0.300), edge=(1.0, 0.56, 0.60), dirt=(0.26, 0.05, 0.08), rough=0.20, wear=0.35, bump=0.015, scale=0.5)
dye('snout', (0.780, 0.150, 0.250), vein=(0.70, 0.12, 0.21), edge=(0.95, 0.40, 0.46), dirt=(0.18, 0.02, 0.04), rough=0.24, bump=0.02)
dye('trade', (0.5, 0.5, 0.5), kind='paper', sheet='trade', rough=0.25, bump=0.0, glow=0.25)
dye('eyeball', (0.930, 0.900, 0.840), kind='glow', glow=0.35, rough=0.15)
dye('ink', (0.014, 0.012, 0.022), edge=(0.05, 0.05, 0.07), rough=0.18, bump=0.0)
dye('gold', (0.900, 0.560, 0.120), vein=(0.80, 0.46, 0.08), edge=(1.0, 0.86, 0.46), dirt=(0.30, 0.15, 0.02), rough=0.24, metal=0.9, bump=0.03)
dye('black', (0.028, 0.026, 0.036), vein=(0.022, 0.02, 0.03), edge=(0.11, 0.10, 0.13), rough=0.45, bump=0.06)
dye('croakSide', (0.5, 0.5, 0.5), kind='paper', sheet='croak_side', rough=0.3, bump=0.0, glow=0.09)
dye('cinderSide', (0.5, 0.5, 0.5), kind='paper', sheet='cinder_side', rough=0.3, bump=0.0, glow=0.09)
dye('croakBrow', (0.5, 0.5, 0.5), kind='paper', sheet='croak_marquee', rough=0.3, bump=0.0, glow=0.9)
dye('cinderBrow', (0.5, 0.5, 0.5), kind='paper', sheet='cinder_marquee', rough=0.3, bump=0.0, glow=0.9)
dye('deskPrint', (0.5, 0.5, 0.5), kind='paper', sheet='desk_print', rough=0.3, bump=0.0)
dye('trimPink', (0.900, 0.070, 0.310), edge=(1.0, 0.36, 0.55), rough=0.3, bump=0.02)
dye('trimFire', (0.950, 0.230, 0.030), edge=(1.0, 0.52, 0.22), rough=0.3, bump=0.02)
for name, colour in (('keyRed', (0.90, 0.05, 0.04)), ('keyBlue', (0.04, 0.22, 0.85)), ('keyYellow', (0.95, 0.62, 0.05)), ('keyGreen', (0.08, 0.62, 0.12)), ('keyWhite', (0.85, 0.85, 0.82))):
    dye(name, colour, kind='glow', glow=0.35, rough=0.25)
dye('cream2', (0.900, 0.790, 0.590), vein=(0.84, 0.70, 0.49), edge=(1.0, 0.95, 0.82), dirt=(0.34, 0.24, 0.13), rough=0.30, wear=0.35, bump=0.015, scale=0.5)
for i, colour in enumerate(((0.90, 0.06, 0.05), (0.95, 0.60, 0.04), (0.08, 0.45, 0.85), (0.20, 0.70, 0.12), (0.90, 0.20, 0.55), (0.92, 0.88, 0.80))):
    dye(f'gum{i}', colour, edge=tuple(min(1, 1.3 * c + 0.1) for c in colour), rough=0.18, bump=0.0)
for sheet_ in ('poster_cinder', 'poster_check', 'poster_side', 'poster_swamp', 'poster_disco', 'collect'):
    dye(sheet_, (0.5, 0.5, 0.5), kind='paper', sheet=sheet_, rough=0.55, bump=0.02, clear=True)
dye('frame', (0.050, 0.044, 0.060), edge=(0.20, 0.18, 0.22), rough=0.35, bump=0.05)


# ---- the booth

def booth(p):
    """All of the room but its flat inner sides, which goes on in tiles: see shell()."""
    # wainscot: cushions of vinyl between rails of brass
    def dado(a, b, inward, count):
        """From a to b along a wall's foot, x and z."""
        a, b, inward = Vector((*a, 0)), Vector((*b, 0)), Vector((*inward, 0))
        way = (b - a) / count
        for i in range(count):
            for row in range(2):
                m = a + way * (i + 0.5)
                y = 0.40 + 0.345 * row
                hx, hy, d = way.length / 2 - 0.006, 0.166, 0.055
                rows = []
                for k, out in ((1.0, 0.0), (1.0, 0.35), (0.93, 0.75), (0.78, 0.95), (0.40, 1.0)):
                    loop = []
                    for j in range(20):
                        t = TAU * j / 20
                        cu, cv = (math.copysign(abs(f(t)) ** 0.34, f(t)) for f in (math.cos, math.sin))
                        q = m + way.normalized() * (cu * hx * k) + inward * (d * out)
                        loop.append(G(q.x, y + cv * hy * k, q.y))
                    rows.append(loop)
                p.add(rings(rows), 'vinyl', 'root', smooth=60)
                p.add(ball((m.x + inward.x * (d + 0.001), y, m.y + inward.y * (d + 0.001)), 0.013, 10, 6), 'brass', 'root')
        for y, h, d in ((0.150, 0.09, 0.045), (0.985, 0.045, 0.075)):
            lo, hi = a + inward * -0.01, b + inward * d
            p.add(block((min(lo.x, hi.x), y - h, min(lo.y, hi.y)), (max(lo.x, hi.x), y + (0.05 if h < 0.05 else h), max(lo.y, hi.y))), 'brass' if h < 0.05 else 'black', 'root', bevel=0.012, segments=2)
    dado((-SIDE, BACK), (SIDE, BACK), (0, 1), 16)
    dado((-SIDE, BACK + 0.06), (-SIDE, FRONT), (1, 0), 6)
    dado((SIDE, BACK + 0.06), (SIDE, FRONT), (-1, 0), 6)
    # what one sees of the walls from outside: planks between beams
    for k in range(20):
        y0 = 0.0 + 0.235 * k
        y1 = y0 + 0.228
        p.add(block((-4.06, y0, -1.70), (4.06, y1, -1.66)), 'planks', 'root', bevel=0.006)
        for s in (-1, 1):
            p.add(block((s * 4.06, y0, -1.70), (s * 4.10, y1, 1.40)), 'planks', 'root', bevel=0.006)
    for s in (-1, 1):
        for z in (-1.66, 1.42):
            p.add(block((s * 4.02, 0.0, z - 0.06), (s * 4.14, 4.72, z + 0.06)), 'beam', 'root', bevel=0.012)
        # where the inner side ends towards the front
        p.add(block((s * 3.985, GROUND, 1.36), (s * 4.03, 4.62, 1.485)), 'brass', 'root', bevel=0.010, segments=2)
    p.add(block((-4.2, 4.70, -1.78), (4.2, 4.78, 1.52)), 'planks', 'root', bevel=0.01)
    for y in (0.16, 4.60):
        p.add(block((-4.12, y - 0.07, -1.73), (4.12, y + 0.07, -1.69)), 'beam', 'root', bevel=0.012)
    # a brow over the front, with its letters, and an awning under it
    p.add(block((-4.14, 4.42, 1.40), (4.14, 5.28, 1.54)), 'vinyl', 'root', bevel=0.02, segments=2)
    for y in (4.42, 5.28):
        p.add(block((-4.18, y - 0.035, 1.38), (4.18, y + 0.035, 1.60)), 'brass', 'root', bevel=0.012, segments=2)
    awning(p)
    # the floor's edge, and what is under it
    for a, b in (((-4.05, -0.02, EDGE - 0.02), (4.05, 0.064, EDGE + 0.05)), ((-4.05, -0.02, 1.36), (-3.99, 0.064, EDGE + 0.05)), ((3.99, -0.02, 1.36), (4.05, 0.064, EDGE + 0.05))):
        p.add(block(a, b), 'brass', 'root', bevel=0.010, segments=2)


def awning(p):
    """Stripes that hang from the brow and end in scallops."""
    n = 24
    wide = 8.28 / n
    for i in range(n):
        x0, x1 = -4.14 + wide * i, -4.14 + wide * (i + 1)
        rows = []
        for t in range(6):
            t /= 5
            z, y = 1.56 + 0.50 * t, 4.40 - 0.12 * t - 0.10 * t * t
            rows.append((z, y))
        loops = [[(x0 + (x1 - x0) * u / 6, y + 0.012 * math.sin(math.pi * u / 6), z) for u in range(7)] for z, y in rows]
        for drop in (0.35, 0.7, 1.0):
            loops.append([(x0 + (x1 - x0) * u / 6, 4.18 - 0.05 - drop * 0.115 * math.sin(math.pi * u / 6) ** 0.55 - 0.02 * drop, 2.062 + 0.006 * drop) for u in range(7)])
        bm = bmesh.new()
        grid = [[bm.verts.new(G(*q)) for q in loop] for loop in loops]
        for a, b in zip(grid, grid[1:]):
            for u in range(6):
                bm.faces.new((a[u], a[u + 1], b[u + 1], b[u]))
        faces = bm.faces[:]
        bmesh.ops.solidify(bm, geom=faces, thickness=0.012)
        p.add(bm, 'awningRed' if i % 2 else 'awningWhite', 'root', smooth=50)


LETTERS = 'ARCADE'


def letters(p):
    """On the brow: each a box of light with a rim."""
    font = bpy.data.fonts.load(os.path.abspath(FONT))
    curve = bpy.data.curves.new('letters', 'FONT')
    curve.body, curve.font, curve.size, curve.align_x, curve.align_y, curve.space_character = LETTERS, font, 0.72, 'CENTER', 'CENTER', 1.25
    for name, extrude, offset, z, stuff in (('rim', 0.045, 0.022, 1.585, 'brass'), ('light', 0.012, 0.0, 1.632, 'letter')):
        curve.extrude, curve.offset, curve.resolution_u = extrude, offset, 3
        obj = bpy.data.objects.new(name, curve)
        bpy.context.scene.collection.objects.link(obj)
        mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(bpy.context.evaluated_depsgraph_get()))
        bm = bmesh.new()
        bm.from_mesh(mesh)
        bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)
        bmesh.ops.transform(bm, matrix=Matrix.Translation(G(0, 4.85, z)) @ Matrix.Rotation(math.pi / 2, 4, 'X'), verts=bm.verts)
        p.add(bm, stuff, 'root', smooth=30)
        bpy.data.objects.remove(obj)


FONT = os.environ.get('LETTERS', 'tmp/showcase/claw/fonts/ofl_bungee_Bungee-Regular.ttf')


def shell(p):
    """The inner sides, flat: floor, back, left, right, ceiling. Their colours go on in tiles, and lie by the place they are at."""
    x, b, f, h = SIDE, BACK, FRONT, 4.685
    p.add(sheet(((-x, GROUND, EDGE), (x, GROUND, EDGE), (x, GROUND, b), (-x, GROUND, b))), 'carpet', 'root', open_=True)
    p.add(sheet(((-x, 0.9, b), (x, 0.9, b), (x, h, b), (-x, h, b))), 'wall', 'root', open_=True)
    p.add(sheet(((-x, 0.9, f), (-x, 0.9, b), (-x, h, b), (-x, h, f))), 'wall', 'root', open_=True)
    p.add(sheet(((x, 0.9, b), (x, 0.9, f), (x, h, f), (x, h, b))), 'wall', 'root', open_=True)
    p.add(sheet(((-x, h, b), (x, h, b), (x, h, f), (-x, h, f))), 'ceiling', 'root', open_=True)


for name in ('carpet', 'wallpaper'):
    dye('wall' if name == 'wallpaper' else name, (0.5, 0.5, 0.5), kind='paper', sheet=name, rough=0.9, bump=0.0, clear=True)
dye('ceiling', (0.020, 0.018, 0.050), rough=0.9, bump=0.0, clear=True)


# ---- the shelf

SHELF = (1.36, 3.84)


def shelf(p):
    x0, x1 = SHELF
    z0, z1 = BACK + 0.10, -1.05
    # its cheeks run up into a round head
    for x in (x0, x1 - 0.05):
        p.add(block((x, GROUND, z0), (x + 0.05, 2.92, z1)), 'coral', 'root', bevel=0.014, segments=2)
        p.add(rod((x + 0.025, GROUND + 0.02, z1), (x + 0.025, 2.92, z1), 0.018, 10), 'chrome', 'root', smooth=60)
    for y in (0.74, 1.44, 2.14):
        p.add(block((x0 + 0.05, y - 0.012, z0), (x1 - 0.05, y + 0.030, z1 + 0.005)), 'oak', 'root', bevel=0.008, segments=2)
        p.add(block((x0 + 0.05, y - 0.030, z1 - 0.015), (x1 - 0.05, y + 0.012, z1 + 0.012)), 'chrome', 'root', bevel=0.006, segments=2)
    p.add(sheet(((x0 + 0.05, 0.70, z0 + 0.012), (x1 - 0.05, 0.70, z0 + 0.012), (x1 - 0.05, 2.92, z0 + 0.012), (x0 + 0.05, 2.92, z0 + 0.012))), 'shelves', 'root', open_=True)
    p.add(block((x0, 0.70, z0 - 0.02), (x1, 2.92, z0 + 0.008)), 'coral', 'root')
    # a cupboard below, two doors
    p.add(block((x0 + 0.05, GROUND + 0.06, z0), (x1 - 0.05, 0.728, z1 - 0.03)), 'enamel', 'root', bevel=0.006)
    m = (x0 + x1) / 2
    for a, b in ((x0 + 0.075, m - 0.012), (m + 0.012, x1 - 0.075)):
        p.add(block((a, GROUND + 0.10, z1 - 0.045), (b, 0.690, z1 - 0.008)), 'enamel', 'root', bevel=0.012, segments=2)
        p.add(block((a + 0.09, GROUND + 0.18, z1 - 0.020), (b - 0.09, 0.615, z1 - 0.002)), 'cream', 'root', bevel=0.010, segments=2)
    for s in (-1, 1):
        p.add(rod((m + s * 0.045, 0.32, z1 + 0.012), (m + s * 0.045, 0.46, z1 + 0.012), 0.009, 8), 'chrome', 'root', smooth=60)
    # its head: a board with a round top, PRIZES on it
    outline = [(-1.27, 0.0), (1.27, 0.0), (1.27, 0.20)] + [(1.27 * math.cos(t) if abs(math.cos(t)) < 0.999 else 1.27, 0.20 + 0.40 * math.sin(t)) for t in [math.pi * i / 24 for i in range(1, 24)]] + [(-1.27, 0.20)]
    p.add(put(slab(outline, 0.10), G(m, 2.90, z1 - 0.03)), 'coral', 'root', bevel=0.014, segments=2)
    p.add(tube([G(m + x * 1.0, 2.90 + z, z1 + 0.022) for x, z in outline[1:]], 0.014, 8), 'chrome', 'root', smooth=60)
    p.add(sheet(((m - 0.86, 2.935, z1 + 0.024), (m + 0.86, 2.935, z1 + 0.024), (m + 0.86, 3.279, z1 + 0.024), (m - 0.86, 3.279, z1 + 0.024))), 'prizes', 'root', open_=True)
    p.add(block((m - 0.875, 2.92, z1 + 0.010), (m + 0.875, 3.294, z1 + 0.022)), 'chrome', 'root', bevel=0.004)


def shelf_bulbs():
    x0, x1 = SHELF
    m, z1 = (x0 + x1) / 2, -1.05
    out = []
    for i in range(23):
        t = math.pi * i / 22
        out.append(((m + 1.225 * math.cos(t), 3.10 + 0.355 * math.sin(t) if 0 < i < 22 else 3.06, z1 + 0.028), (0, 0, 1), 2, i / 2))
    for i in range(14):
        for s, x in ((0, x0 + 0.025), (1, x1 - 0.025)):
            out.append(((x, 0.95 + 0.145 * i, z1 + 0.024), (0, 0, 1), 2, (-(14 - i) if s else 22 + 14 - i) / 2))
    return out


def shelf_strips(p):
    x0, x1 = SHELF
    for y in (1.408, 2.108, 2.880):
        p.add(rod((x0 + 0.08, y, -1.10), (x1 - 0.08, y, -1.10), 0.012, 8), 'tubes', 'root')


# ---- the pig

PIG = (-2.6, -1.25)


def pig(p):
    """Toys go in at its mouth, coins come out below. As high as a man's chest, its ears above."""
    x, z = PIG
    at = (x, z)
    p.add(turned_square([(-0.03, GROUND), (-0.03, 0.14)], (0.43, 0.29), 0.08, at), 'kick', 'root')
    p.add(turned_square([(-0.02, 0.125), (0, 0.145), (0, 1.36), (-0.012, 1.46), (-0.05, 1.55), (-0.115, 1.62), (-0.20, 1.655)], (0.44, 0.30), 0.13, at, 8), 'pig', 'root', smooth=60)
    for y in (0.145, 0.66):
        p.add(turned_square([(-0.01, y - 0.018), (0.012, y - 0.012), (0.017, y), (0.012, y + 0.012), (-0.01, y + 0.018)], (0.44, 0.30), 0.13, at, 8), 'chrome', 'root', smooth=60)
    f = z + 0.30
    # ears
    for s in (-1, 1):
        ear = rings([[Vector((s * (0.04 + w * u), d * v, h)) for u, v in ((1, 0), (0.7, 0.8), (0, 1), (-0.7, 0.8), (-1, 0), (-0.7, -0.45), (0, -0.55), (0.7, -0.45))]
                     for h, w, d in ((0, 0.105, 0.045), (0.05, 0.115, 0.050), (0.11, 0.095, 0.042), (0.17, 0.055, 0.028), (0.205, 0.012, 0.010))])
        p.add(put(ear, G(x + s * 0.27, 1.56, z + 0.06), (-14, s * 26, s * -10)), 'pig', 'root', smooth=80)
    # eyes: lamps under heavy lids
    for s in (-1, 1):
        e = (x + s * 0.165, 1.33, f - 0.012)
        p.add(hoop((e[0], e[1], e[2] + 0.008), (0, 0, 1), 0.078, 0.013, 28), 'chrome', 'root', smooth=60)
        p.add(ball(e, 0.074, 20, 12, (1, 1, 0.55)), 'eyeball', 'root', smooth=80)
        p.add(ball((e[0] - s * 0.012, e[1] - 0.010, e[2] + 0.026), 0.034, 14, 8, (1, 1, 0.55)), 'ink', 'root', smooth=80)
        p.add(ball((e[0] - s * 0.012 - 0.012, e[1] + 0.006, e[2] + 0.043), 0.009, 8, 6), 'eyeball', 'root')
        half = ball((e[0], e[1], e[2]), 0.081, 20, 12, (1, 1, 0.58))
        bmesh.ops.bisect_plane(half, geom=half.verts[:] + half.edges[:] + half.faces[:], plane_co=G(e[0], e[1] + 0.026, e[2]), plane_no=G(s * 0.14, 1, 0), clear_inner=True)
        p.add(half, 'pig', 'root', smooth=80, open_=True)
    # the snout, whose nostrils are slots
    p.add(lathe((x, 1.10, f - 0.01), (0, 0, 1), [(0.175, 0), (0.170, 0.03), (0.150, 0.075), (0.146, 0.095), (0.138, 0.105), (0.02, 0.107)], 32), 'snout', 'root', smooth=60)
    for s in (-1, 1):
        p.add(block((x + s * 0.052 - 0.013, 1.055, f + 0.092), (x + s * 0.052 + 0.013, 1.145, f + 0.099)), 'ink', 'root', bevel=0.004)
        p.add(ball((x + s * 0.335, 1.13, f - 0.030), 0.060, 14, 8, (1, 0.7, 0.45)), 'snout', 'root', smooth=80)
    # the mouth: a flap a toy goes in at
    p.add(put(slab([(0.235 * math.cos(t), 0.085 * math.sin(t) * (1.0 if math.sin(t) < 0 else 0.55) + (0.045 * math.cos(t) ** 2)) for t in [TAU * i / 28 for i in range(28)]], 0.03), G(x, 0.845, f)), 'chrome', 'root', bevel=0.006, smooth=50)
    p.add(put(slab([(0.212 * math.cos(t), 0.066 * math.sin(t) * (1.0 if math.sin(t) < 0 else 0.5) + (0.045 * math.cos(t) ** 2)) for t in [TAU * i / 28 for i in range(28)]], 0.03), G(x, 0.845, f + 0.004)), 'ink', 'root', bevel=0.004, smooth=50)
    # below: what it does, and the bowl for the coins
    p.add(sheet(((x - 0.30, 0.41, f + 0.012), (x + 0.30, 0.41, f + 0.012), (x + 0.30, 0.62, f + 0.012), (x - 0.30, 0.62, f + 0.012)), ((0.0, 0.05), (1, 0.05), (1, 0.95), (0, 0.95))), 'trade', 'root', open_=True)
    p.add(block((x - 0.315, 0.395, f - 0.02), (x + 0.315, 0.635, f + 0.009)), 'chrome', 'root', bevel=0.006)
    p.add(block((x - 0.17, 0.20, f - 0.01), (x + 0.17, 0.35, f + 0.012)), 'chrome', 'root', bevel=0.010, segments=2)
    p.add(block((x - 0.145, 0.222, f - 0.01), (x + 0.145, 0.328, f + 0.015)), 'ink', 'root', bevel=0.006)
    p.add(lathe((x, 0.20, f + 0.03), (0, 1, 0), [(0.10, 0), (0.135, 0.012), (0.152, 0.045), (0.146, 0.046), (0.125, 0.020), (0.02, 0.014)], 24), 'chrome', 'root', smooth=60)
    rng = random.Random(5)
    for i in range(9):
        t, r = rng.uniform(0, TAU), rng.uniform(0.01, 0.085)
        p.add(disc((x + r * math.cos(t), 0.222 + 0.007 * i, f + 0.03 + r * math.sin(t) * 0.8), (rng.uniform(-0.3, 0.3), 1, rng.uniform(-0.3, 0.3)), 0.034, 0.0035, 18, 0.001), 'gold', 'root')
    # its tail, on the side one sees
    spring = [G(x + 0.44 + 0.012 * i / 2, 0.92 + 0.045 * math.sin(i * 0.9), z - 0.05 + 0.045 * math.cos(i * 0.9)) for i in range(17)]
    p.add(tube(spring, [0.016 - 0.0005 * i for i in range(17)], 8), 'pig', 'root', smooth=70)


# ---- the cabinets: at the left side, their screens to the middle

CABINETS = ((-0.32, 'croak'), (0.62, 'cinder'))
# from the side: x from the wall, y
PROFILE = [(0.0, 0.0), (0.66, 0.0), (0.66, 0.10), (0.70, 0.12), (0.70, 0.80), (0.86, 0.90), (0.86, 0.965), (0.60, 1.045), (0.42, 1.54), (0.62, 1.64), (0.62, 1.86), (0.56, 1.90), (0.0, 1.90)]


def cabinet_at(p, z, name):
    half, wall = 0.36, -3.93
    trim = 'trimPink' if name == 'croak' else 'trimFire'
    side = [(wall + x, GROUND + y) for x, y in PROFILE]
    # the cheeks, with a coloured edge, and their print
    for s in (-1, 1):
        zs = z + s * half
        p.add(rings([[G(x, y, zs - 0.018) for x, y in side], [G(x, y, zs + 0.018) for x, y in side]]), trim, 'root', bevel=0.007, segments=2, smooth=30)
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        made = []
        for x, y in PROFILE:
            v = bm.verts.new(G(wall + 0.012 + x * 0.972, GROUND + 0.012 + y * 0.988, zs + s * 0.0192))
            u = x / 0.79
            v[own] = (u + 0.12 if s > 0 else 0.88 - u, y / 1.90, 0)
            made.append(v)
        bm.faces.new(made)
        bmesh.ops.triangulate(bm, faces=bm.faces)
        bm.normal_update()
        if sum(f.normal.dot(G(0, 0, s)) for f in bm.faces) < 0:
            bmesh.ops.reverse_faces(bm, faces=bm.faces)
        p.add(bm, name + 'Side', 'root', open_=True)
    inner = half - 0.018
    def across(points, stuff, **more):
        p.add(rings([[G(wall + x, GROUND + y, z - inner) for x, y in points], [G(wall + x, GROUND + y, z + inner) for x, y in points]]), stuff, 'root', **more)
    across([(0.02, 0.0), (0.60, 0.0), (0.60, 0.10), (0.655, 0.12), (0.655, 0.78), (0.02, 0.78)], 'black')
    across([(0.02, 0.78), (0.655, 0.78), (0.82, 0.885), (0.835, 0.935), (0.58, 1.012), (0.02, 1.012)], 'black')
    across([(0.02, 1.012), (0.50, 1.012), (0.34, 1.50), (0.02, 1.50)], 'black')
    across([(0.02, 1.50), (0.345, 1.50), (0.345, 1.57), (0.585, 1.665), (0.585, 1.875), (0.02, 1.875)], 'black')
    # the print under the hands
    a, b = (0.840, 0.940), (0.585, 1.018)
    p.add(sheet(((wall + a[0], GROUND + a[1], z + inner), (wall + a[0], GROUND + a[1], z - inner), (wall + b[0], GROUND + b[1], z - inner), (wall + b[0], GROUND + b[1], z + inner))), 'deskPrint', 'root', open_=True)
    along = lambda t: (wall + a[0] + (b[0] - a[0]) * t, GROUND + a[1] + (b[1] - a[1]) * t)
    up = Vector((0.078, 0.255)).normalized()
    stick = along(0.5)
    p.add(disc((stick[0], stick[1] + 0.003, z + 0.19), (up.x, up.y, 0), 0.034, 0.004, 18), 'black', 'root')
    p.add(rod((stick[0], stick[1], z + 0.19), (stick[0] + up.x * 0.075, stick[1] + up.y * 0.075, z + 0.19), 0.007, 8), 'chrome', 'root')
    p.add(ball((stick[0] + up.x * 0.09, stick[1] + up.y * 0.09, z + 0.19), 0.022, 14, 8), trim, 'root', smooth=80)
    for i in range(6):
        q = along(0.36 + 0.34 * (i // 3) + 0.05 * (i % 3))
        w = z - 0.02 - 0.085 * (i % 3)
        p.add(disc((q[0], q[1] + 0.004, w), (up.x, up.y, 0), 0.026, 0.004, 16), 'black', 'root')
        p.add(disc((q[0] + up.x * 0.008, q[1] + up.y * 0.008, w), (up.x, up.y, 0), 0.020, 0.007, 16, 0.003), ('keyRed', 'keyBlue', 'keyYellow', 'keyGreen', 'keyWhite', 'keyRed')[i], 'root')
    # the brow, lit from behind
    y0, y1, x = 1.672, 1.868, 0.590
    p.add(sheet(((wall + x, GROUND + y0, z + inner), (wall + x, GROUND + y0, z - inner), (wall + x, GROUND + y1, z - inner), (wall + x, GROUND + y1, z + inner))), name + 'Brow', 'root', open_=True)
    # a door for the coins
    p.add(block((wall + 0.650, 0.28, z - 0.13), (wall + 0.668, 0.62, z + 0.13)), 'steel', 'root', bevel=0.006)
    for s in (-1, 1):
        p.add(block((wall + 0.664, 0.48, z + s * 0.055 - 0.028), (wall + 0.676, 0.56, z + s * 0.055 + 0.028)), 'coinred', 'root', bevel=0.005)
        p.add(block((wall + 0.672, 0.495, z + s * 0.055 - 0.004), (wall + 0.679, 0.545, z + s * 0.055 + 0.004)), 'ink', 'root')
    # what frames the screen
    lower, upper = (0.488, 1.030), (0.345, 1.490)
    for w in (-1, 1):
        p.add(rings([[G(wall + lower[0] + dx, GROUND + lower[1], z + w * k) for dx, k in ((0, inner), (0.03, inner), (0.0, inner - 0.055))], [G(wall + upper[0] + dx, GROUND + upper[1], z + w * k) for dx, k in ((0, inner), (0.03, inner), (0.0, inner - 0.055))]]),
              'black', 'root')


def cabinets(p):
    for z, name in CABINETS:
        cabinet_at(p, z, name)


def screens(p):
    """The two pictures, each on its half of the sheet."""
    wall = -3.93
    for i, (z, name) in enumerate(CABINETS):
        half = 0.285
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        grid = []
        for r in range(7):
            row = []
            for c in range(9):
                u, v = c / 8, r / 6
                bulge = 0.020 * (1 - (2 * u - 1) ** 2) * (1 - (2 * v - 1) ** 2) + 0.006
                x, y = 0.492 + (0.342 - 0.492) * v, 1.030 + 0.462 * v
                n = Vector((0.462, 0.150)).normalized()
                vert = bm.verts.new(G(wall + x + n.x * bulge, GROUND + y + n.y * bulge, z + half - 2 * half * u))
                vert[own] = (u, v, i)
                row.append(vert)
            grid.append(row)
        for a, b in zip(grid, grid[1:]):
            for c in range(8):
                bm.faces.new((a[c], a[c + 1], b[c + 1], b[c]))
        p.add(bm, 'screen', 'root', open_=True, smooth=180)


dye('screen', (0.10, 0.30, 0.55), kind='glow', glow=0.8, rough=0.2, clear=True)


# ---- by the right wall: gum, and pictures

GUM = (3.42, 0.55)


def gum(p):
    x, z = GUM
    p.add(lathe((x, GROUND, z), (0, 1, 0), [(0.17, 0), (0.17, 0.02), (0.12, 0.04), (0.035, 0.07), (0.030, 0.10), (0.030, 0.62), (0.05, 0.66), (0.115, 0.69)], 28), 'coral', 'root', smooth=50)
    p.add(turned_square([(-0.02, 0.745), (0, 0.76), (0, 0.965), (-0.025, 0.99)], (0.13, 0.13), 0.035, (x, z)), 'coral', 'root', smooth=50)
    p.add(block((x - 0.145, 0.80, z - 0.055), (x - 0.125, 0.93, z + 0.055)), 'chrome', 'root', bevel=0.006)
    p.add(disc((x - 0.150, 0.885, z), (1, 0, 0), 0.034, 0.010, 20, 0.003), 'chrome', 'root')
    p.add(block((x - 0.172, 0.879, z - 0.030), (x - 0.155, 0.891, z + 0.030)), 'chrome', 'root', bevel=0.003)
    p.add(block((x - 0.150, 0.800, z - 0.030), (x - 0.140, 0.836, z + 0.030)), 'ink', 'root')
    p.add(lathe((x, 0.985, z), (0, 1, 0), [(0.10, 0), (0.115, 0.010), (0.115, 0.03), (0.095, 0.045)], 28), 'chrome', 'root', smooth=60)
    p.add(lathe((x, 1.375, z), (0, 1, 0), [(0.085, 0), (0.098, 0.012), (0.098, 0.035), (0.07, 0.065), (0.015, 0.075), (0.018, 0.095), (0.004, 0.105)], 28), 'coral', 'root', smooth=60)
    rng = random.Random(3)
    made = []
    tries = 0
    while len(made) < 150 and tries < 60000:
        tries += 1
        q = Vector((rng.uniform(-1, 1), rng.uniform(-1, 1), rng.uniform(-1, 1)))
        if q.length > 1:
            continue
        at = q * 0.165
        if at.y > 0.055 or at.length < 0.105:
            continue
        if all((at - o).length > 0.036 for o in made):
            made.append(at)
            p.add(ball((x + at.x, 1.205 + at.y, z + at.z), 0.0205, 8, 6), f'gum{rng.randrange(6)}', 'root', smooth=80)


def pictures(p):
    def hung(sheet_, a, b, y0, y1, out):
        """From a to b on a wall, x and z, its left first."""
        a, b, out = Vector((a[0], 0, a[1])), Vector((b[0], 0, b[1])), Vector((out[0], 0, out[1]))
        way = (b - a).normalized()
        q = lambda v, y, d: (v.x + out.x * d, y, v.z + out.z * d)
        p.add(sheet((q(a, y0, 0.026), q(b, y0, 0.026), q(b, y1, 0.026), q(a, y1, 0.026))), sheet_, 'root', open_=True)
        lo, hi = a - way * 0.03, b + way * 0.03
        for u0, u1, w0, w1 in ((lo, hi, y0 - 0.03, y0), (lo, hi, y1, y1 + 0.03), (lo, a, y0, y1), (b, hi, y0, y1)):
            p.add(block(q(u0, w0, 0.0), q(u1, w1, 0.036)), 'frame', 'root', bevel=0.005)
        p.add(block(q(lo, y0, 0.0), q(hi, y1, 0.022)), 'frame', 'root')
    # over the cabinets, over the pig, on the right side
    hung('poster_swamp', (-4.0, 0.92), (-4.0, 0.32), 2.18, 2.98, (1, 0))
    hung('poster_disco', (-4.0, -0.02), (-4.0, -0.62), 2.18, 2.98, (1, 0))
    hung('poster_cinder', (-1.92, BACK), (-1.26, BACK), 1.62, 2.50, (0, 1))
    hung('poster_check', (4.0, -0.62), (4.0, 0.04), 1.60, 2.48, (-1, 0))
    hung('poster_side', (4.0, 0.34), (4.0, 1.00), 1.60, 2.48, (-1, 0))


# ---- light

def strings():
    """Four lines of lamps under the ceiling: their hooks, and how far they hang."""
    out = []
    for i, (x0, x1) in enumerate(((-3.6, -2.7), (-1.3, -1.7), (1.3, 1.7), (3.6, 2.7))):
        line = []
        for k in range(25):
            t = k / 24
            line.append((x0 + (x1 - x0) * t, 4.58 - 0.34 * (1 - (2 * t - 1) ** 2), BACK + 0.04 + (FRONT - 0.02 - BACK) * t))
        out.append(line)
    return out


def wires(p):
    for line in strings():
        p.add(tube([G(*q) for q in line], 0.006, 5), 'black', 'root')
        for q in line[2:-1:3]:
            p.add(rod((q[0], q[1] - 0.045, q[2]), (q[0], q[1] + 0.004, q[2]), 0.014, 8), 'black', 'root')


def string_bulbs():
    out = []
    for i, line in enumerate(strings()):
        for k, q in enumerate(line[2:-1:3]):
            out.append(((q[0], q[1] - 0.068, q[2]), (0, -1, 0), 3, (k + i) / 2))
    return out


def brow_bulbs():
    out = []
    for i in range(41):
        for row, y in enumerate((4.505, 5.195)):
            out.append(((-4.0 + 0.2 * i, y, 1.545), (0, 0, 1), 4 + row, i / 2))
    return out
