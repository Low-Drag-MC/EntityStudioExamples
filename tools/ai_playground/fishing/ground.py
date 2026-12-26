"""blender -b --factory-startup --python ground.py -- <assets folder> [land|lost]: what lies in the bottle, and what the bottle lies on.

`land` is all that is painted with pictures that go on and on: sand, rocks, weeds, the wreck, the stand with its plate, the stopper. Its corners'
colours tint those pictures, their alpha is how much light gets there (of the weeds: how loosely they stand). `lost` is a model with pictures of
its own: the things that were lost, and the palm. All of it is in the places of the rules. LOOK and ONLY as for the fish."""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
import numpy as np
from mathutils import Matrix, Vector, noise

import atlas
import kit
import pier
from kit import ball, box, dye, lathe, lerp, place, put, ring_of, rings, tube
from pier import at, bed, radius
from shapes import TAU, button, facing, smooth_line

FLOOR = -16.1
frac = lambda x: x - math.floor(x)


def noisy(p, scale=1.0, seed=0.0):
    return noise.noise(Vector(p) * scale + Vector((seed, 3.1 * seed, -seed)))


def between(a, b, x):
    return kit.between(a, b, x)


# ---- meshes with colours and pictures that repeat

class Land:
    """Gathers corners, each with its colour, its light and its place on the picture."""

    def __init__(self):
        self.made = {}

    def add(self, which, corners, colours, faces, uvs=None):
        old = self.made.setdefault(which, ([], [], [], []))
        base = len(old[0])
        old[0].extend(corners)
        old[1].extend(colours)
        old[2].extend([tuple(base + i for i in f) for f in faces])
        old[3].extend(uvs or [(0.0, 0.0)] * len(corners))

    def grid(self, which, rows, colours, uvs=None, turned=False, closed=False):
        n = len(rows[0])
        faces = []
        for r in range(len(rows) - 1):
            for c in range(n if closed else n - 1):
                a, b = r * n + c, r * n + (c + 1) % n
                f = (a, b, b + n, a + n)
                faces.append(f[::-1] if turned else f)
        self.add(which, [q for row in rows for q in row], [q for row in colours for q in row], faces, uvs and [q for row in uvs for q in row])

    def boxes(self, which, a, b, wide, high, up=(0, 0, 1), tint=(1, 1, 1), step=1.0, scale=0.5, seed=0.0, taper=1.0, light=None):
        """A timber from a to b; its picture's grain runs along it."""
        a, b, up = Vector(a), Vector(b), Vector(up)
        way = (b - a).normalized()
        up = (up - way * up.dot(way)).normalized()
        side = up.cross(way)
        long = (b - a).length
        n = max(1, round(long / step))
        k = wide / 2, high / 2
        for (u, v), (s, t) in ((((side), (up)), k), (((up), (-side)), k[::-1]), (((-side), (-up)), k), (((-up), (side)), k[::-1])):
            rows, colours, uvs = [], [], []
            for i in range(n + 1):
                g = i / n
                size = 1 + (taper - 1) * g
                rows.append([a + way * (long * g) + (u * x * s + v * t) * size for x in (-1, 1)])
                colours.append([(*[c * (0.92 + 0.10 * noisy(q, 0.4, seed)) for c in tint], light(q) if light else 1.0) for q in rows[-1]])
                uvs.append([(x * s * scale + 0.17 * seed + 0.31 * t, (long * g) * scale + 0.13 * seed) for x in (-1, 1)])
            self.grid(which, rows, colours, uvs, turned=False)
        for g, w in ((0, -way), (1, way)):
            size = 1 + (taper - 1) * g
            c = a + way * (long * g)
            q = [c + (side * x * k[0] + up * y * k[1]) * size for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
            f = (0, 1, 2, 3)
            self.add(which, q, [(*[0.8 * v for v in tint], light(p) if light else 1.0) for p in q], [f if g else f[::-1]], [(x * 0.2 + seed, y * 0.05) for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))])

    def solid(self, which, bm, colour, uv=None):
        bm.verts.ensure_lookup_table()
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        bm.normal_update()
        self.add(which, [v.co.copy() for v in bm.verts], [colour(v.co, v.normal) for v in bm.verts], [[v.index for v in f.verts] for f in bm.faces],
                 [uv(v.co) for v in bm.verts] if uv else None)
        bm.free()

    def objects(self, smooth):
        out = []
        for which, (corners, colours, faces, uvs) in self.made.items():
            mesh = bpy.data.meshes.new(which + '_mesh')
            mesh.from_pydata(corners, [], faces)
            layer = mesh.color_attributes.new('Col', 'FLOAT_COLOR', 'POINT')
            layer.data.foreach_set('color', np.array(colours, np.float32).ravel())
            mesh.color_attributes.render_color_index = 0
            mesh.color_attributes.active_color = layer
            uv = mesh.uv_layers.new(name='UVMap')
            for loop in mesh.loops:
                uv.data[loop.index].uv = uvs[loop.vertex_index]
            mesh.validate()
            obj = bpy.data.objects.new(which + '_mesh', mesh)
            bpy.context.scene.collection.objects.link(obj)
            mesh.materials.append(bpy.data.materials.new(which))
            kit.shade(obj, smooth.get(which, 40))
            out.append(obj)
        return out


# ---- the sand

# where something lies on the sand it is darker about it: x, z, how far
SHADES = [(-7.2, 20, 3.6), (7.8, 25, 2.2), (-5.5, 40, 2.6), (3.4, 49, 3.0), (2.2, 33.5, 2.6), (3.4, 35.5, 2.6), (4.6, 38, 2.6)]


def shade(x, z):
    k = 1.0
    for x0, z0, r in SHADES:
        k *= 1 - 0.55 * math.exp(-((x - x0) ** 2 + (z - z0) ** 2) / (r * r))
    return k


def sand(land):
    deep, wide = 118, 44
    top, tint, belly, under = [], [], [], []
    for j in range(deep + 1):
        z = min(59.9, 1.0 + j * 0.5)
        r = radius(z)
        edge = r - 0.3
        glass = lambda x, off: -math.sqrt(max(0.0, (r - off) ** 2 - x * x))
        while edge > 0.2 and bed(edge, z) <= glass(edge, 0.25) + 1e-3:
            edge -= 0.05
        while edge < r - 0.3 and bed(edge + 0.05, z) > glass(edge + 0.05, 0.25):
            edge += 0.05
        a, b, c, d = [], [], [], []
        for i in range(wide + 1):
            x = edge * (2 * i / wide - 1) * 1.02
            y = bed(x, z)
            free = 1 - abs(2 * i / wide - 1) ** 6
            y += free * (0.10 * noisy((x, z, 0), 0.55, 3) + 0.035 * math.sin(2.6 * z + 1.3 * math.sin(x * 0.8) + 2 * noisy((x, z, 0), 0.3)))
            a.append(at(x, y, z))
            warm = 0.5 + 0.5 * noisy((x, z, 0), 0.22, 7)
            stone = between(0.25, 0.6, noisy((x, z, 0), 0.9, 9) + 0.25 * noisy((x, z, 0), 3.1, 2))
            colour = lerp((0.86, 0.83, 0.76), (0.98, 0.93, 0.80), warm)
            # towards the glass it goes over into silt: from above the sand has no edge
            silt = between(0.45, 0.97, max(abs(2 * i / wide - 1), (z - 52) / 8) + 0.16 * noisy((x, z, 0), 0.6, 4))
            colour = lerp(lerp(colour, (0.55, 0.58, 0.56), 0.6 * stone), (0.055, 0.075, 0.065), silt)
            b.append((*colour, shade(x, z) * (1 - 0.6 * silt)))
            c.append(at(x, min(glass(x, 0.06), y), z))
            # layers, as sand settles
            low = min(glass(x, 0.06), y)
            band = 0.86 + 0.10 * math.sin(low * 7 + 0.4 * math.sin(z * 0.7)) + 0.05 * noisy((low * 3, z, 0), 1.0)
            d.append((band, band * 0.96, band * 0.88, 1.0))
        top.append(a)
        tint.append(b)
        belly.append(c)
        under.append(d)
    land.grid('sand', top, tint, turned=True)
    land.grid('sand', belly, under, turned=False)


# ---- rocks

ROCKS = (('reef', (-7.2, -7.4, 20), None, 3.0, 6), ('tooth', (7.8, -6.4, 25), None, 2.7, 6), ('stack', (-5.6, -11, 40), (-5.2, -0.6, 40.4), 1.7, 6), ('boulder', (3.4, -11.6, 49), None, 2.2, 5))


def craggy(d, seed):
    """How far a rock reaches towards d, as a share of its size: slabs and cracks."""
    q = d * 1.45 + Vector((seed, 0, 0)) + 0.18 * noise.noise_vector(d * 3 + Vector((seed, 0, 1)))
    far, at_ = noise.voronoi(q)
    # each cell is a slab with a face of its own
    face = (Vector(at_[0]) - Vector((seed, 0, 0))).normalized()
    slab = min(far[1] - far[0], 0.30) / 0.30
    flat = 0.93 / max(0.55, d.dot(face)) if d.dot(face) > 0.4 else 1.0
    fine = noise.fractal(d * 4 + Vector((seed, 2, 1)), 1.0, 2.1, 5)
    return min(1.10, flat) * (0.86 + 0.14 * slab ** 0.6) + 0.07 * noisy(d, 1.7, seed) + 0.045 * fine


def rock_tone(q, n, seed):
    """q as Blender has it: z is height."""
    top = between(0.15, 0.85, n.z)
    grey = lerp((0.60, 0.64, 0.70), (0.86, 0.83, 0.78), 0.5 + 0.6 * noisy(q, 0.8, seed))
    dry = between(-0.05, 0.35, q.z)
    algae = lerp((0.42, 0.58, 0.40), (0.62, 0.62, 0.34), 0.5 + 0.7 * noisy(q, 1.3, seed + 3))
    colour = lerp(grey, algae, 0.75 * top * (1 - dry) * between(-0.25, 0.35, noisy(q, 0.9, seed + 5) + 0.2))
    pink = between(0.18, 0.40, noisy(q, 1.1, seed + 9)) * (1 - dry) * 0.7
    colour = lerp(colour, (0.92, 0.52, 0.56), pink)
    orange = between(0.30, 0.46, noisy(q, 1.7, seed + 13)) * (1 - dry) * 0.8
    colour = lerp(colour, (0.98, 0.62, 0.30), orange)
    # where the water goes up and down it is black
    band = math.exp(-((q.z - 0.02) / 0.26) ** 2)
    colour = lerp(colour, (0.24, 0.27, 0.26), 0.8 * band)
    return tuple(c * (0.9 + 0.12 * dry) for c in colour)


def rocks(land):
    for k, (name, a, b, r, fine) in enumerate(ROCKS):
        bm = bmesh.new()
        bmesh.ops.create_icosphere(bm, subdivisions=fine, radius=1.0)
        a = at(*a)
        b = at(*b) if b else None
        floor_ = bed(-a.x, a.y)
        for v in bm.verts:
            d = v.co.copy()
            far = craggy(d, 3.7 * k)
            if b is None:
                q = a + d * r * far
            else:
                # a column: flat on its top, wider at its foot
                t = (d.z + 1) / 2
                q = a.lerp(b, min(1, max(0, t * 1.12 - 0.02)))
                out = Vector((d.x, d.y, 0))
                out = out / max(out.length, 1e-3) * min(1.0, out.length * 1.45)
                h = q.z
                size = r * (1.35 - 0.42 * t + 0.10 * noisy((h * 0.8, k, 0), 1.0)) * (0.86 + 0.30 * noisy((d.x * 1.8, d.y * 1.8, h * 0.45), 1.0, 5) + 0.10 * craggy(d, 9))
                # in layers, each a step further out than the one over it
                h = h * 0.75 + 0.5 * noisy((d.x, d.y, h * 0.3), 1.2, 4)
                size *= 1.0 - 0.20 * (h - math.floor(h)) ** 2.5 * between(1.0, 0.8, t)
                q = q + out * size + Vector((0, 0, 2.3 * between(0.86, 1.0, t)))
                # the beach lies on it
                q.z = min(q.z, 0.93 + 0.05 * d.x)
            if q.z < floor_ - 0.6:
                q.z = floor_ - 0.6
            v.co = q
        def tone(q, n, seed=1.7 * k, low=floor_, middle=a):
            hollow = between(-0.35, 0.30, (q - middle).normalized().dot(n) - 0.75)
            return (*rock_tone(q, n, seed), max(0.25, min(1.0, (0.45 + 0.55 * hollow) * (0.45 + 0.55 * between(low, low + 1.4, q.z)) * (0.80 + 0.20 * n.z))))
        land.solid('rock', bm, tone)
    # small ones on the sand
    rng = random.Random(21)
    for k in range(70):
        x, z = rng.uniform(-10.5, 10.5), rng.uniform(8, 57)
        y = bed(x, z)
        if y < -math.sqrt(max(0, (radius(z) - 0.9) ** 2 - x * x)):
            continue
        r = 0.14 + 0.42 * rng.random() ** 2.5
        bm = bmesh.new()
        bmesh.ops.create_icosphere(bm, subdivisions=2, radius=1.0)
        turn = Matrix.Rotation(rng.uniform(0, TAU), 3, 'Z')
        for v in bm.verts:
            d = v.co.copy()
            v.co = at(x, y, z) + turn @ Vector((d.x * 1.25, d.y * 0.95, d.z * 0.7)) * r * (craggy(d, 5.1 * k) + 0.05)
        land.solid('rock', bm, lambda q, n, s=2.3 * k, low=y: (*rock_tone(q, n, s), 0.5 + 0.5 * between(low - 0.05, low + 0.3, q.z)))


# ---- what grows

GREENS = (((0.10, 0.22, 0.10), (0.42, 0.50, 0.16)), ((0.07, 0.22, 0.20), (0.24, 0.58, 0.42)), ((0.26, 0.09, 0.13), (0.70, 0.24, 0.30)), ((0.20, 0.17, 0.06), (0.66, 0.52, 0.18)))


def leaf(land, root, way, long, wide, colours, seed, segs=9, curl=0.25):
    """A leaf that stands up from root and leans towards way."""
    way = Vector((way[0], way[1], 0)).normalized()
    side = Vector((-way.y, way.x, 0))
    rows, tint = [], []
    for i in range(segs + 1):
        t = i / segs
        half = wide / 2 * (0.35 + 0.65 * math.sin(math.pi * min(1, t * 1.6) / 2)) * (1 - max(0, (t - 0.55) / 0.45) ** 2.2) + 0.004
        c = Vector(root) + Vector((0, 0, long * t * (1 - 0.10 * curl * t))) + way * (curl * long * t * t) + side * (0.06 * long * math.sin(5 * t + seed))
        ruffle = 0.35 * half * math.sin(11 * t + seed * 2)
        rows.append([c - side * half + way * ruffle, c + way * (0.25 * half), c + side * half - way * ruffle])
        colour = lerp(colours[0], colours[1], t ** 0.8)
        tint.append([(*[v * k for v in colour], 0.05 + 0.95 * t) for k in (1.05, 0.72, 1.05)])
    land.grid('weed', rows, tint)


def weeds(land):
    rng = random.Random(33)
    for i in range(46):
        z = 9 + 45 * frac(i * 0.6180339)
        x = (frac(i * 0.7548777 + 0.2) * 2 - 1) * 10.5
        y = bed(x, z)
        high = min(-y - 1.2, 1.6 + 3.4 * abs(math.sin(i * 2.4)))
        if high < 0.4:
            continue
        kind = i % 4
        colours = GREENS[(i * 7 + i // 5) % 4]
        if kind in (0, 1):
            # kelp: long, broad, few
            for k in range(6):
                a = TAU * k / 6 + i
                q = at(x + 0.22 * math.cos(a), y - 0.08, z + 0.22 * math.sin(a))
                leaf(land, q, (math.cos(a), math.sin(a)), high * rng.uniform(0.6, 1.0), rng.uniform(0.20, 0.34), colours, k + i, 11, rng.uniform(0.10, 0.28))
        elif kind == 2:
            # grass: thin and thick together
            for k in range(26):
                a, r = rng.uniform(0, TAU), 0.75 * math.sqrt(rng.random())
                x0, z0 = x + r * math.cos(a), z + r * math.sin(a)
                leaf(land, at(x0, bed(x0, z0) - 0.05, z0), (math.cos(a), math.sin(a)), high * rng.uniform(0.22, 0.48), rng.uniform(0.045, 0.075), GREENS[1 if i % 8 < 4 else 0], k, 5, rng.uniform(0.15, 0.4))
        else:
            # ferns: a stalk with leaflets
            for k in range(5):
                a = TAU * k / 5 + i
                long = high * rng.uniform(0.40, 0.66)
                q = at(x + 0.12 * math.cos(a), y - 0.05, z + 0.12 * math.sin(a))
                way = Vector((-math.cos(a), math.sin(a), 0))
                side = Vector((-way.y, way.x, 0))
                for s in range(1, 14):
                    t = s / 14
                    c = q + Vector((0, 0, long * t)) + way * (0.35 * long * t * t)
                    w = 0.30 * long * (1 - t) ** 0.8 * min(1, t * 5)
                    for e in (-1, 1):
                        tip = c + side * (e * w) + Vector((0, 0, 0.35 * w)) + way * 0.05
                        thin = 0.035 * (1 - 0.5 * t)
                        colour = lerp(colours[0], colours[1], 0.3 + 0.7 * t)
                        land.add('weed', [c - Vector((0, 0, thin)), tip, c + Vector((0, 0, thin))], [(*colour, 0.1 + 0.8 * t), (*[v * 1.15 for v in colour], 0.15 + 0.85 * t), (*colour, 0.1 + 0.8 * t)], [(0, 1, 2)])
    # corals on the rocks, that hardly give way
    spots = [((-7.2, -7.4, 20), 3.0, 9), ((7.8, -6.4, 25), 2.7, 8), ((3.4, -11.6, 49), 2.2, 4), ((-5.45, -8.0, 40), 1.9, 5)]
    for (cx, cy, cz), r, count in spots:
        for k in range(count):
            a, lift = rng.uniform(0, TAU), rng.uniform(0.05, 0.9)
            d = Vector((math.cos(a) * math.cos(lift), math.sin(a) * math.cos(lift), math.sin(lift)))
            root = at(cx, cy, cz) + d * r * 0.95
            colour = ((0.92, 0.32, 0.36), (0.95, 0.58, 0.22), (0.86, 0.80, 0.62), (0.62, 0.34, 0.74))[(k + int(r * 3)) % 4]
            if k % 3 == 0:
                for s in range(9):
                    b = rng.uniform(0, TAU)
                    end = root + (d + 0.75 * Vector((math.cos(b), math.sin(b), 0.6 * rng.random()))).normalized() * rng.uniform(0.25, 0.5)
                    bm = tube([root - d * 0.1, root.lerp(end, 0.5), end], [0.055, 0.050, 0.066], 6)
                    land.solid('weed', bm, lambda q, n, e=end, c=colour: (*[v * (0.55 + 0.45 * between(0.4, 0.0, (q - e).length)) for v in c], 0.30))
            else:
                side = d.cross(Vector((0, 0, 1))).normalized()
                up = side.cross(d)
                turn = rng.uniform(0, TAU)
                side, up = side * math.cos(turn) + up * math.sin(turn), up * math.cos(turn) - side * math.sin(turn)
                branch(land, root - d * 0.05, d, side, rng.uniform(0.38, 0.62), 0.040, colour, rng, 4)


def branch(land, root, way, side, long, thick, colour, rng, left):
    end = root + way * long
    land.solid('weed', tube([root, end], [thick, thick * 0.72], 4), lambda q, n, c=colour, k=left: (*[v * (1.05 - 0.14 * k) for v in c], 0.32))
    if left > 0:
        for s in (-1, 1):
            turn = math.radians(rng.uniform(18, 38)) * s
            branch(land, end, (way * math.cos(turn) + side * math.sin(turn)).normalized(), side, long * rng.uniform(0.60, 0.80), thick * 0.72, colour, rng, left - 1)


# ---- the wreck

def wreck(land):
    a, b = at(1.2, -10.9, 31.5), at(5.4, -10.3, 39.5)
    way = (b - a).normalized()
    long = (b - a).length + 1.8
    middle = (a + b) / 2
    side = way.cross(Vector((0, 0, 1))).normalized()
    up = side.cross(way)
    # it lies on its side, the deck towards the middle of the bottle and up
    lean = math.radians(-52)
    side, up = side * math.cos(lean) + up * math.sin(lean), up * math.cos(lean) - side * math.sin(lean)
    m = Matrix((side, way, up)).transposed().to_4x4()
    m = Matrix.Translation(middle + Vector((0, 0, -0.1))) @ m
    beam = lambda t: 1.50 * (math.sin(math.pi * min(1, 0.10 + 0.86 * t)) ** 0.62)
    deck = lambda t: 0.62 + 0.42 * (2 * t - 1) ** 2
    rng = random.Random(15)
    planks, n = 9, 30

    def hull(t, s, out=0.0):
        """t along it, s from the left rim round the keel to the right one, -1 to 1."""
        w = beam(t)
        angle = s * math.pi / 2
        x = w * math.copysign(abs(math.sin(angle)) ** 0.72, math.sin(angle))
        z = deck(t) - (deck(t) + 1.35 * min(1, 1.6 * w / 1.5)) * abs(math.cos(angle)) ** 0.62
        k = 1 + out / max(0.4, math.hypot(x, z - 0.2))
        return Vector((x * k, (t - 0.5) * long, 0.2 + (z - 0.2) * k))
    gone = lambda t, s: (0.40 < t < 0.60 + 0.10 * math.sin(9 * s) and 0.18 < abs(s) < 0.86 and s > 0) or (t > 0.90 + 0.05 * math.sin(14 * s))
    tone = lambda i, t: lerp((0.42, 0.55, 0.52), (0.62, 0.50, 0.40), 0.5 + 0.8 * noisy((i * 0.7, t * 3, 1), 1.0, 4))
    for i in range(planks * 2):
        for j in range(n):
            t0, t1 = j / n, (j + 1) / n
            s0, s1 = i / planks - 1, (i + 1) / planks - 1
            if gone((t0 + t1) / 2 + 0.02 * math.sin(i * 5.0), (s0 + s1) / 2):
                continue
            for out, turned in ((0.05, False), (-0.05, True)):
                q = [m @ hull(t, s, out + (0.02 if out > 0 and abs(s) == max(abs(s0), abs(s1)) else 0)) for t, s in ((t0, s0), (t0, s1), (t1, s1), (t1, s0))]
                c = tone(i, t0)
                dark = 1.0 if out > 0 else 0.35
                moss = [between(-0.2, 0.9, p_.z - (middle.z - 0.4)) for p_ in q]
                colours = [(*lerp(c, (0.40, 0.62, 0.36), 0.35 * k), dark * (0.45 + 0.55 * between(-0.9, 0.3, p_.z - middle.z))) for k, p_ in zip(moss, q)]
                uv = [(t * long / 4, -s * planks / 8) for t, s in ((t0, s0), (t0, s1), (t1, s1), (t1, s0))]
                land.add('strakes', q, colours, [(0, 1, 2, 3) if turned else (3, 2, 1, 0)], uv)
    wood = lambda q0, q1, w, h, up_, seed, tint=(0.62, 0.60, 0.52): land.boxes('plank', m @ Vector(q0), m @ Vector(q1), w, h, m.to_3x3() @ Vector(up_), tint, 0.8, 0.5, seed)
    for j in range(13):
        t = 0.06 + 0.84 * j / 12
        line = [m @ hull(t, s, -0.13) for s in np.linspace(-0.98, 0.98, 15)]
        bm = tube(line, 0.075, 4, 5.0)
        land.solid('plank', bm, lambda q, n: (0.42, 0.42, 0.36, 0.7), lambda q: (q.x * 0.5, q.z * 0.5))
    # deck planks, some of them missing
    for k in range(9):
        x = -1.2 + 0.3 * k
        for t0, t1 in ((0.05, 0.33), (0.35, 0.62), (0.64, 0.88)):
            if rng.random() < 0.30:
                continue
            half = min(beam(t0 + 0.03), beam(t1 - 0.03))
            if abs(x) + 0.14 > half:
                continue
            wood((x, (t0 - 0.5) * long, deck(t0) - 0.10), (x + rng.uniform(-0.03, 0.03), (t1 - 0.5) * long, deck(t1) - 0.10 + rng.uniform(-0.05, 0.05)), 0.27, 0.05, (0, 0, 1), k + t0)
    for s in (-1, 1):
        for j in range(16):
            t0, t1 = 0.03 + 0.87 * j / 16, 0.03 + 0.87 * (j + 1) / 16
            if s > 0 and 0.42 < t0 < 0.60:
                continue
            q0, q1 = hull(t0, s, 0.0), hull(t1, s, 0.0)
            wood(q0 + Vector((0, 0, 0.05)), q1 + Vector((0, 0, 0.05)), 0.17, 0.10, (0, 0, 1), j, (0.70, 0.62, 0.50))
    # a cabin, its door open
    base = Vector((0, 0.22 * long, deck(0.72) - 0.08))
    for (x0, y0, x1, y1), h in (((-0.62, -0.7, 0.62, -0.7), 0.82), ((-0.62, 0.7, 0.62, 0.7), 0.82), ((-0.62, -0.7, -0.62, 0.7), 0.82), ((0.62, -0.7, 0.62, 0.7), 0.82)):
        for r in range(3):
            z = 0.14 + 0.27 * r
            wood(base + Vector((x0, y0, z)), base + Vector((x1, y1, z)), 0.265, 0.05, (y1 - y0, x0 - x1, 0), r + x0, (0.78, 0.70, 0.52))
    for r in range(5):
        wood(base + Vector((-0.66 + 0.33 * r, -0.8, 0.86)), base + Vector((-0.66 + 0.33 * r, 0.8, 0.86)), 0.32, 0.05, (0, 0, 1), r, (0.50, 0.42, 0.36))
    # its mast, and what is left of a sail
    foot, top = at(3.6, -9.4, 36), at(7.0, -3.4, 34)
    land.solid('plank', tube([foot - (top - foot) * 0.12, foot, foot.lerp(top, 0.5), top], [0.21, 0.21, 0.185, 0.14], 9), lambda q, n: (0.66, 0.58, 0.44, 0.95), lambda q: (q.y * 0.25, (q - foot).length * 0.4))
    d = (top - foot).normalized()
    cross = d.cross(Vector((0.2, 1, 0.1))).normalized()
    yard = foot.lerp(top, 0.80)
    p0, p1 = yard - cross * 1.7, yard + cross * 1.5
    land.solid('plank', tube([p0, yard, p1], [0.06, 0.10, 0.06], 7), lambda q, n: (0.60, 0.52, 0.40, 0.95), lambda q: (q.z * 0.3, q.x * 0.5))
    for turned in (False, True):
        rows, colours, uvs = [], [], []
        for r in range(11):
            t = r / 10
            row, tint, uv = [], [], []
            for c in range(15):
                u = c / 14
                torn = 1 - 0.30 * abs(math.sin(u * 9 + 1)) * (1 if c % 2 else 0.55)
                q = p0.lerp(p1, 0.04 + 0.92 * u) - Vector((0, 0, 0.05 + 2.5 * t * torn)) + d * (-0.30 * t) + cross.cross(d) * (0.28 * math.sin(3 * u + 2.5 * t) * t)
                row.append(q)
                tint.append((0.80, 0.88, 0.80, 0.95))
                uv.append((u * 1.1, -t * 0.85))
            rows.append(row)
            colours.append(tint)
            uvs.append(uv)
        land.grid('canvas', rows, colours, uvs, turned)


# ---- outside

def stand(land):
    centre, r = 0.0, 14.93
    tint = (0.74, 0.47, 0.30)
    for z in (14.0, 48.0):
        half, low, high = 1.15, FLOOR, -7.4
        n = 48
        reach = math.sqrt(r * r - high * high)
        # its two faces: from the arc down to the floor
        arc = [(-reach + 2 * reach * i / n) for i in range(n + 1)]
        top = [-math.sqrt(max(0, r * r - x * x)) for x in arc]
        xs = [-reach - 1.3] + [-reach - 0.02] + arc + [reach + 0.02] + [reach + 1.3]
        tops = [high] + [high] + top + [high] + [high]
        foot = lambda x: low + 0.0
        for face, turned in ((-half, False), (half, True)):
            rows, colours, uvs = [], [], []
            for g in np.linspace(0, 1, 7):
                rows.append([at(x, foot(x) + (t - foot(x)) * g, z + face) for x, t in zip(xs, tops)])
                colours.append([(*[c * (0.92 + 0.10 * noisy(q, 0.3)) for c in tint], (0.45 + 0.55 * between(0, 1.6, q.z - low)) * (0.62 + 0.38 * between(0.0, 1.3, t - q.z))) for q, t in zip(rows[-1], tops)])
                # boards lie across: the grain along x
                uvs.append([((foot(x) + (t - foot(x)) * g) * 0.30, x * 0.30) for x, t in zip(xs, tops)])
            land.grid('plank', rows, colours, uvs, turned)
        rim = [at(x, t, 0) for x, t in zip(xs, tops)]
        ring = [at(-reach - 1.3, low, 0)] + rim + [at(reach + 1.3, low, 0)]
        for i, (p, q) in enumerate(zip(ring, ring[1:])):
            rows = [[p + Vector((0, z - half, 0)), p + Vector((0, z + half, 0))], [q + Vector((0, z - half, 0)), q + Vector((0, z + half, 0))]]
            land.grid('plank', rows, [[(*tint, 0.75)] * 2] * 2, [[(0, i * 0.3), (0.7, i * 0.3)], [(0, i * 0.3 + 0.3), (0.7, i * 0.3 + 0.3)]], turned=True)
        # green baize where the glass lies
        rows = []
        for x, t in zip(arc, top):
            n_ = Vector((x, 0, t)).normalized()
            rows.append([Vector((-(x - n_.x * 0.10), z + e * (half + 0.12), t - n_.z * 0.10)) for e in (-1, 1)])
        land.grid('felt', rows, [[(0.20, 0.42, 0.30, 0.55)] * 2 for _ in rows], turned=True)
        for e in (-1, 1):
            rows = [[Vector((-(x - Vector((x, 0, t)).normalized().x * k), z + e * (half + 0.12), t - Vector((x, 0, t)).normalized().z * k)) for k in (0.10, -0.30)] for x, t in zip(arc, top)]
            land.grid('felt', rows, [[(0.22, 0.46, 0.33, 0.9)] * 2 for _ in rows], turned=e > 0)
        # feet and caps
        for s in (-1, 1):
            land.boxes('plank', at(s * (reach - 2.2), low + 0.35, z), at(s * (reach + 2.1), low + 0.35, z), 3.0, 0.70, (0, 0, 1), [0.8 * c for c in tint], 0.8, 0.3, s)
            land.boxes('plank', at(s * (reach - 0.25), high + 0.14, z), at(s * (reach + 1.55), high + 0.14, z), 2.7, 0.30, (0, 0, 1), [1.05 * c for c in tint], 0.8, 0.3, s + 3)
    for s in (-1, 1):
        x = s * 11.2
        for y, w in ((FLOOR + 1.35, 1.0), (FLOOR + 5.6, 0.8)):
            land.boxes('plank', at(x, y, 13.0), at(x, y, 49.0), w, w, (0, 0, 1), tint, 1.5, 0.3, s + y)
        for z0, z1 in ((14.6, 24.5), (47.4, 37.5)):
            land.boxes('plank', at(x, FLOOR + 1.6, z0), at(x, FLOOR + 5.4, z1), 0.55, 0.45, (1, 0, 0), [0.92 * c for c in tint], 1.0, 0.3, s + z0)
        # the plate with its name
        c, wide, tall = at(x + s * 0.62, FLOOR + 3.45, 31), 11.0, 2.75
        lean = math.radians(10)
        up = Vector((s * math.sin(lean), 0, math.cos(lean)))
        along = Vector((0, 1, 0)) * (-s)
        out = Vector((-s * math.cos(lean), 0, math.sin(lean)))
        for k, (w, t, thick, stuff, tone) in enumerate(((wide + 0.7, tall + 0.7, 0.0, 'plank', (0.55, 0.32, 0.20)), (wide, tall, 0.13, 'plaque', (1.0, 1.0, 1.0)))):
            q = [c + along * (e * w / 2) + up * (f * t / 2) + out * thick for e, f in ((-1, 1), (1, 1), (1, -1), (-1, -1))]
            uv = [(0, 1), (1, 1), (1, 0), (0, 0)] if stuff == 'plaque' else [(0, 0), (0, 3), (1, 3), (1, 0)]
            land.add(stuff, q, [(*tone, 1.0)] * 4, [(3, 2, 1, 0)], uv)
        for e, f, w, h in ((0, 1, wide + 0.9, 0.30), (0, -1, wide + 0.9, 0.30), (1, 0, 0.30, tall + 0.9), (-1, 0, 0.30, tall + 0.9)):
            q = c + along * (e * (wide / 2 + 0.24)) + up * (f * (tall / 2 + 0.24)) + out * 0.08
            half = (along * w / 2) if w > h else (up * h / 2)
            land.boxes('gilt', q - half, q + half, min(w, h), 0.26, out, (0.86, 0.66, 0.30), 2.0, 0.3, e + f)
        for f in (-0.9, 0.9):
            land.boxes('plank', c + along * (f * wide * 0.36) - out * 0.5 - up * 1.9, c + along * (f * wide * 0.36) - out * 0.12 + up * 1.7, 0.5, 0.3, out, tint, 1.0, 0.3, f)
    # a ladder of rope from the ground to the door
    for s in (-1, 1):
        line = [at(s * 0.42 + 0.05 * math.sin(h * 0.9), h, -8.75 - 0.35 * math.sin(math.pi * (h - FLOOR) / 17)) for h in np.linspace(FLOOR + 0.05, 1.1, 26)]
        land.solid('felt', tube(line, 0.05, 6), lambda q, n: (0.72, 0.60, 0.42, 0.9))
        land.boxes('plank', at(s * 0.42, FLOOR - 0.1, -9.0), at(s * 0.42, FLOOR + 0.9, -8.8), 0.16, 0.16, (0, 1, 0), tint, 1.0, 0.4, s)
    for k in range(41):
        h = FLOOR + 0.45 + 0.40 * k
        if h > 0.9:
            break
        z = -8.75 - 0.35 * math.sin(math.pi * (h - FLOOR) / 17)
        land.boxes('plank', at(-0.52, h, z), at(0.52, h, z), 0.13, 0.055, (0, 0, 1), (0.95, 0.74, 0.50), 1.1, 0.4, k)


def stopper(land):
    m = Matrix.Translation(at(9.6, FLOOR + 3.02, -10.5)) @ Matrix.Rotation(math.radians(-32), 4, 'Z') @ Matrix.Rotation(math.radians(86.5), 4, 'X')
    rows = [(0.02, -3.4), (2.0, -3.4), (2.78, -3.38), (2.90, -3.22), (2.98, -1.0), (3.06, 1.4), (3.12, 3.05), (3.0, 3.24), (2.0, 3.28), (0.02, 3.28)]
    fine = []
    for (r0, z0), (r1, z1) in zip(rows, rows[1:]):
        for t in np.linspace(0, 1, 5)[:-1]:
            fine.append((r0 + (r1 - r0) * t, z0 + (z1 - z0) * t))
    fine.append(rows[-1])
    bm = lathe(fine, 48, wave=lambda t: 1 + 0.004 * math.sin(9 * t))
    for v in bm.verts:
        v.co += v.co.normalized() * 0.03 * noisy(v.co, 1.6)
    inverse = m.inverted()

    def tone(q, n):
        own = inverse @ q
        # the end that was in the neck is dark from the sea, and wet a little way up
        wet = between(-1.6, -3.0, own.z + 0.35 * noisy(own, 0.9))
        colour = lerp((0.98, 0.95, 0.90), (0.50, 0.42, 0.44), wet)
        return (*colour, 0.40 + 0.60 * between(FLOOR, FLOOR + 2.2, q.z))
    land.solid('cork', kit.moved(bm, m), tone)


def land(assets, look, only):
    kit.fresh()
    made = Land()
    sand(made)
    rocks(made)
    weeds(made)
    wreck(made)
    stand(made)
    stopper(made)
    objects = made.objects({'sand': 80, 'rock': 48, 'weed': 60, 'canvas': 80, 'felt': 60, 'cork': 50, 'strakes': 24, 'plank': 30})
    import build_fish
    for obj in objects:
        if obj.name == 'rock_mesh':
            mod = obj.modifiers.new('fewer', 'DECIMATE')
            mod.ratio = 0.42
            kit.apply(obj)
            kit.shade(obj, 48)
        print('LOOK', obj.name, build_fish.triangles(obj), 'triangles', [round(v, 1) for v in obj.dimensions])
    if look:
        seen(look, objects)
    if not only:
        os.makedirs(f'{assets}/es/sources', exist_ok=True)
        for obj in objects:
            obj.data.materials.clear()
            obj.data.materials.append(bpy.data.materials.get(obj.name.replace('_mesh', '')) or bpy.data.materials.new(obj.name.replace('_mesh', '')))
        kit.export(f'{assets}/es/sources/land.glb', objects)


def seen(folder, objects):
    """A quick look, by the corners' colours alone."""
    for obj in objects:
        name = obj.name.replace('_mesh', '')
        n = kit.Nodes(obj.data.materials[0])
        out = n.new('ShaderNodeOutputMaterial')
        colour = n.new('ShaderNodeAttribute', attribute_name='Col')
        b = n.new('ShaderNodeBsdfDiffuse')
        tint = n.mix(1.0, colour.outputs['Color'], n.new('ShaderNodeCombineColor', {'Red': colour.outputs['Alpha'], 'Green': colour.outputs['Alpha'], 'Blue': colour.outputs['Alpha']}).outputs[0], 'MULTIPLY') if name != 'weed' else colour.outputs['Color']
        tile = {'plank': 'plank', 'strakes': 'strakes', 'canvas': 'canvas', 'plaque': 'plaque'}.get(name)
        if tile:
            tint = n.mix(1.0, tint, n.new('ShaderNodeTexImage', {'Vector': n.new('ShaderNodeUVMap').outputs[0]}, image=bpy.data.images.load(f"{kit.DRAWN['folder']}/{tile}.png")).outputs['Color'], 'MULTIPLY')
        n.set(b.inputs['Color'], tint)
        n.set(out.inputs['Surface'], b.outputs[0])
    atlas.shots(folder, 'q', 'land', (('bed', at(-2, 1, 12), at(1, -9, 34), 24), ('wreck', at(-3, -4, 29), at(4, -9.5, 36), 28), ('reef', at(-1, -4, 11), at(-7, -8, 21), 28), ('stack', at(1, 2.5, 30), at(-5, -3, 40), 28)), 6.0)
    for obj in objects:
        if obj.name in ('sand_mesh', 'rock_mesh', 'weed_mesh', 'wreck_mesh', 'strakes_mesh', 'canvas_mesh'):
            obj.hide_render = True
    atlas.shots(folder, 'q', 'land', (('stand', at(48, -4, -18), at(0, -8, 28), 28), ('neck', at(16, -11, -30), at(0, -9, -4), 24)), 12.0)


# ---- what was lost

dye('gold', (0.78, 0.50, 0.15), edge=(1.0, 0.82, 0.42), dirt=(0.05, 0.13, 0.09), rough=0.28, metal=0.9, scale=1.4, bump=0.12)
dye('silver', (0.62, 0.65, 0.66), edge=(0.92, 0.94, 0.95), dirt=(0.05, 0.10, 0.09), rough=0.26, metal=0.9, scale=1.4, bump=0.12)
dye('bronze', (0.44, 0.21, 0.09), edge=(0.80, 0.50, 0.26), dirt=(0.05, 0.17, 0.13), rough=0.40, metal=0.8, scale=1.4, bump=0.2)
dye('steel', (0.30, 0.32, 0.34), edge=(0.60, 0.62, 0.64), dirt=(0.16, 0.06, 0.03), rough=0.42, metal=0.8, scale=1.4, bump=0.25)
dye('dial', (0.7, 0.7, 0.7), kind='paper', sheet='dial', rough=0.3, bump=0.05, glow=0.30)
dye('hand', (0.02, 0.04, 0.16), rough=0.2, metal=0.6, scale=3)
dye('ivory', (0.80, 0.75, 0.62), vein=(0.66, 0.58, 0.42), edge=(0.92, 0.89, 0.80), dirt=(0.20, 0.22, 0.13), rough=0.24, scale=1.0, bump=0.08)
dye('ink', (0.014, 0.014, 0.018), rough=0.3, bump=0.0)
dye('thimble', (0.60, 0.62, 0.62), edge=(0.92, 0.94, 0.95), dirt=(0.05, 0.08, 0.07), rough=0.3, metal=0.9, relief='dimples', times=(5, 5), sunk=0.8, bump=0.9)
dye('button_a', (0.55, 0.07, 0.06), edge=(0.85, 0.40, 0.32), dirt=(0.12, 0.03, 0.02), rough=0.25, scale=1.6, bump=0.06)
dye('button_b', (0.06, 0.24, 0.40), edge=(0.35, 0.58, 0.75), dirt=(0.02, 0.07, 0.10), rough=0.25, scale=1.6, bump=0.06)
dye('button_c', (0.72, 0.50, 0.12), edge=(0.95, 0.80, 0.45), dirt=(0.18, 0.11, 0.03), rough=0.25, scale=1.6, bump=0.06)
dye('button_d', (0.70, 0.68, 0.62), edge=(0.95, 0.94, 0.90), dirt=(0.18, 0.18, 0.13), rough=0.25, scale=1.6, bump=0.06)
dye('marble', (0.5, 0.5, 0.5), kind='skin', painted=True, rough=0.04, scale=1.0, bump=0.0, wear=0.0, glow=0.10)
dye('gem', (0.05, 0.32, 0.72), vein=(0.02, 0.15, 0.5), kind='glow', glow=0.45, rough=0.04)
dye('duck', (0.86, 0.58, 0.03), vein=(0.72, 0.42, 0.02), edge=(0.97, 0.80, 0.30), dirt=(0.22, 0.20, 0.03), rough=0.38, scale=1.2, bump=0.05)
dye('beak', (0.74, 0.20, 0.03), edge=(0.92, 0.45, 0.15), rough=0.38, scale=1.2, bump=0.05)
dye('lens', (0.10, 0.17, 0.18), edge=(0.4, 0.5, 0.5), rough=0.05, scale=1.0, bump=0.0)
dye('horn', (0.12, 0.045, 0.020), vein=(0.42, 0.20, 0.06), edge=(0.55, 0.32, 0.14), rough=0.22, scale=1.2, kind='skin', spotted=0.8, spots=7, bump=0.05)
dye('pen', (0.020, 0.075, 0.062), vein=(0.05, 0.16, 0.13), edge=(0.25, 0.42, 0.36), rough=0.18, scale=1.2, bump=0.04)
dye('bulb', (1.0, 0.72, 0.34), vein=(0.9, 0.5, 0.2), kind='glow', glow=0.34, rough=0.06)
dye('bark', (0.40, 0.29, 0.18), vein=(0.20, 0.13, 0.08), edge=(0.62, 0.50, 0.34), rough=0.85, scale=1.4, bump=0.5, wear=0.8)
dye('frond', (0.20, 0.42, 0.10), vein=(0.10, 0.26, 0.06), edge=(0.55, 0.62, 0.22), dirt=(0.06, 0.13, 0.04), rough=0.5, scale=1.6, bump=0.25)
dye('beach', (0.70, 0.56, 0.34), vein=(0.56, 0.42, 0.24), rough=0.95, scale=2.0, bump=0.3)
dye('nut', (0.155, 0.080, 0.034), rough=0.7, scale=3.0)


def lost(p):
    rng = random.Random(41)
    on = lambda x, z, lift=0.0: at(x, bed(x, z) + lift, z)
    add = lambda bm, stuff, **more: p.add(bm, stuff, 'all', **more)
    # a pocket watch that leans on the reef and still goes, slowly
    m = facing(on(-3.75, 17.2, 0.95), Vector((-0.42, -0.72, 0.62)), (0.15, 0, 1))
    add(lathe([(0.10, -0.26), (0.80, -0.22), (1.08, -0.08), (1.14, 0.0), (1.10, 0.09), (1.02, 0.12), (0.985, 0.07), (0.97, 0.06)], 44), 'gold', smooth=40, at=m)
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    middle = bm.verts.new((0, 0, 0.062))
    middle[own] = Vector((0.5, 0.5, 0))
    ring = []
    for k in range(40):
        a = TAU * k / 40
        v = bm.verts.new((0.985 * math.cos(a), 0.985 * math.sin(a), 0.062))
        v[own] = Vector((0.5 + 0.497 * math.cos(a), 0.5 + 0.497 * math.sin(a), 0))
        ring.append(v)
    for k in range(40):
        bm.faces.new((middle, ring[k], ring[(k + 1) % 40]))
    p.add(bm, 'dial', 'all', at=m, open_=True)
    for a, long, wide in ((305, 0.50, 0.052), (62, 0.78, 0.036)):
        t = math.radians(90 - a)
        way = Vector((math.cos(t), math.sin(t), 0))
        side = Vector((-way.y, way.x, 0))
        q = [way * -0.10 - side * wide * 0.4, way * long * 0.62 - side * wide, way * long, way * long * 0.62 + side * wide, way * -0.10 + side * wide * 0.4]
        add(rings([[v + Vector((0, 0, z)) for v in q] for z in (0.085, 0.10)]), 'hand', at=m)
    add(lathe([(0.055, 0.07), (0.055, 0.115), (0.02, 0.125)], 14), 'gold', at=m)
    add(put(lathe([(0.13, 0), (0.15, 0.05), (0.15, 0.17), (0.10, 0.22), (0.01, 0.23)], 14, wave=lambda t: 1 + 0.05 * math.cos(14 * t)), (0, 1.12, 0), (-90, 0, 0)), 'gold', smooth=40, at=m)
    add(ring_of([m @ Vector((0.24 * math.cos(TAU * k / 20), 1.42 + 0.24 * math.sin(TAU * k / 20), 0)) for k in range(20)], 0.045, 7), 'gold', smooth=80)
    chain = smooth_line([m @ Vector((0, 1.68, 0)), m @ Vector((0.5, 1.6, 0.4)), on(-3.4, 15.2, 0.10), on(-2.4, 14.6, 0.07), on(-1.5, 15.3, 0.07), on(-0.8, 14.7, 0.07)], 9)
    gone, k = 0.0, 0
    for a, b in zip(chain, chain[1:]):
        gone += (b - a).length
        if gone > 0.17:
            gone, k = 0.0, k + 1
            f = facing(b, (b - a), (0.3, 0.1, 1))
            f = f @ Matrix.Rotation(math.pi / 2 * (k % 2), 4, 'Z')
            add(ring_of([f @ Vector((0.062 * math.cos(TAU * i / 10), 0, 0.105 * math.sin(TAU * i / 10))) for i in range(10)], 0.022, 5), 'gold', smooth=80)
    # a teaspoon, its bowl in the sand
    m = Matrix.Translation(on(4.4, 14.2, -0.15)) @ Matrix.Rotation(math.radians(-38), 4, 'Z') @ Matrix.Rotation(math.radians(50), 4, 'X')
    rows = []
    for t in np.linspace(0, 1, 13):
        half = 0.62 * math.sin(math.pi * min(1, 0.05 + 0.93 * t) ** 0.85) ** 0.75
        y = -0.9 + 1.85 * t
        deep = 0.34 * math.sin(math.pi * t) ** 0.8
        front = [Vector((half * u, deep * (1 - u * u), y)) for u in np.linspace(-1, 1, 11)]
        rows.append(front + [v + Vector((0, 0.045, 0)) for v in front[::-1]])
    add(rings(rows), 'silver', smooth=70, at=m)
    add(tube([m @ Vector(q) for q in ((0, 0.05, 0.85), (0, -0.02, 1.4), (0, -0.05, 2.6), (0, 0.0, 3.7), (0, 0.10, 4.35), (0, 0.16, 4.6))], [0.10, 0.085, 0.10, 0.17, 0.25, 0.12], 10, flat=0.45), 'silver', smooth=70)
    # spectacles on the tooth: it seems to look at one
    c = at(7.0, -4.55, 23.1)
    m = facing(c, Vector((0.35, -0.80, 0.52)), (0, 0, 1))
    for s in (-1, 1):
        q = [m @ Vector((s * 0.98 + 0.74 * math.cos(TAU * k / 28), 0.66 * math.sin(TAU * k / 28), 0)) for k in range(28)]
        add(ring_of(q, 0.085, 8), 'horn', smooth=80)
        add(put(lathe([(0.70, -0.02), (0.70, 0.01), (0.35, 0.045), (0.01, 0.055)], 26, squash=0.90), (s * 0.98, 0, 0)), 'lens', smooth=80, at=m)
        add(tube([m @ Vector(v) for v in ((s * 1.70, 0.25, -0.02), (s * 1.86, 0.27, -0.12), (s * 1.92, 0.22, -1.1), (s * 1.94, 0.05, -2.2), (s * 1.93, -0.45, -2.65))], [0.085, 0.085, 0.06, 0.07, 0.09], 7, flat=0.7), 'horn', smooth=70)
    add(tube(smooth_line([m @ Vector(v) for v in ((-0.27, 0.15, 0.02), (0, 0.28, 0.06), (0.27, 0.15, 0.02))], 4), 0.075, 7), 'horn', smooth=70)
    # a thimble, on its side
    m = Matrix.Translation(on(-3.0, 26.4, 0.52)) @ Matrix.Rotation(0.7, 4, 'Z') @ Matrix.Rotation(math.radians(112), 4, 'X')
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    profile = [(0.80, 0.0), (0.84, 0.05), (0.78, 0.10), (0.74, 0.35), (0.68, 0.80), (0.60, 1.18), (0.42, 1.38), (0.02, 1.44)]
    grid = []
    for r, z in profile:
        row = []
        for k in range(33):
            v = bm.verts.new((r * math.cos(TAU * k / 32), r * math.sin(TAU * k / 32), z))
            v[own] = Vector((k / 32, z / 4, 0)) if z > 0.12 else Vector((0.02, 0.02, 0))
            row.append(v)
        grid.append(row)
    for a, b in zip(grid, grid[1:]):
        for k in range(32):
            bm.faces.new((a[k], a[k + 1], b[k + 1], b[k]))
    p.add(bm, 'thimble', 'all', smooth=60, at=m, open_=True)
    add(lathe([(0.80, 0.0), (0.72, 0.02), (0.66, 0.6), (0.50, 1.2), (0.01, 1.30)], 32), 'steel', smooth=60, at=m)
    add(ring_of([m @ Vector((0.81 * math.cos(TAU * k / 32), 0.81 * math.sin(TAU * k / 32), 0.01)) for k in range(32)], 0.055, 6), 'thimble', smooth=80)
    # marbles with a twist of colour in them
    for k, (x, z, r, one, two) in enumerate(((-0.9, 11.9, 0.44, (0.05, 0.30, 0.55), (0.85, 0.80, 0.55)), (0.35, 13.0, 0.62, (0.60, 0.10, 0.08), (0.90, 0.60, 0.12)), (5.6, 21.2, 0.78, (0.06, 0.42, 0.26), (0.75, 0.85, 0.80)),
                                            (-8.6, 28.0, 0.55, (0.42, 0.10, 0.50), (0.90, 0.75, 0.85)))):
        bm = ball(r, n=48, m=32)
        turn = Matrix.Rotation(1.1 * k, 3, (0.4, 0.8, 0.2))

        def swirl(q, n, one=one, two=two, r=r, turn=turn):
            d = turn @ (q / r)
            wave = math.sin(2 * math.atan2(d.y, d.x) + 3.2 * d.z)
            return lerp(lerp((0.30, 0.42, 0.42), one, between(-0.3, 0.3, wave)), two, between(0.55, 0.95, wave))
        add(kit.moved(kit.paint(bm, swirl), Matrix.Translation(on(x, z, r * 0.72))), 'marble', smooth=180)
    # buttons, coins
    for k, (x, z, r, lean, turn, stuff) in enumerate(((1.9, 17.4, 0.62, 28, 40, 'button_a'), (-5.6, 24.6, 0.52, 8, 100, 'button_b'), (8.2, 17.6, 0.70, 62, 210, 'button_c'), (-1.0, 30.8, 0.58, 14, 15, 'button_d'), (0.0, 42.5, 0.66, 40, 300, 'button_a'),
                                                      (2.7, 18.6, 0.40, 6, 0, 'button_d'))):
        m = Matrix.Translation(on(x, z, 0.06 + r * 0.75 * math.sin(math.radians(lean)))) @ Matrix.Rotation(math.radians(turn), 4, 'Z') @ Matrix.Rotation(math.radians(lean), 4, 'X')
        add(button(r, 0.26, 30), stuff, smooth=45, at=m)
        for i in range(4):
            a = TAU * (i + 0.5) / 4
            add(put(ball(r * 0.13, n=10, m=5), (r * 0.28 * math.cos(a), r * 0.28 * math.sin(a), r * 0.158), scale=(1, 1, 0.15)), 'ink', smooth=60, at=m)
    for x, z, lean, turn, stuff in ((-2.2, 21.0, 4, 0, 'gold'), (-1.6, 21.5, 24, 130, 'silver'), (-2.6, 22.0, 10, 70, 'bronze'), (6.2, 30.0, 70, 160, 'gold'), (-7.6, 36.0, 12, 0, 'silver'), (1.0, 27.5, 6, 0, 'bronze')):
        m = Matrix.Translation(on(x, z, 0.05 + 0.6 * math.sin(math.radians(lean)))) @ Matrix.Rotation(math.radians(turn), 4, 'Z') @ Matrix.Rotation(math.radians(lean), 4, 'X')
        add(lathe([(0.60, 0.0), (0.62, 0.015), (0.62, 0.085), (0.60, 0.10), (0.54, 0.10), (0.525, 0.082), (0.01, 0.082)], 40), stuff, smooth=35, at=m)
        star = [((0.36 if i % 2 == 0 else 0.15) * math.cos(TAU * i / 12), (0.36 if i % 2 == 0 else 0.15) * math.sin(TAU * i / 12)) for i in range(12)]
        add(rings([[(a, b, h) for a, b in star] for h in (0.07, 0.104)]), stuff, bevel=0.008, at=m)
    # a domino and a die
    m = Matrix.Translation(on(2.6, 23.4, 0.70)) @ Matrix.Rotation(0.5, 4, 'Z') @ Matrix.Rotation(math.radians(-32), 4, 'X')
    add(put(box(1.0, 0.30, 2.0), (0, 0, -1.0)), 'ivory', bevel=0.05, segments=2, at=m)
    add(put(box(0.86, 0.02, 0.035), (0, -0.155, 0)), 'ink', at=m)
    for x, z in ((0, 0.5), (-0.27, 0.77), (0.27, 0.23), (-0.27, -0.23), (0.27, -0.77), (-0.27, -0.77), (0.27, -0.23)):
        add(put(ball(0.090, n=12, m=6), (x, -0.150, z), scale=(1, 0.18, 1)), 'ink', smooth=80, at=m)
    m = Matrix.Translation(on(-4.8, 13.0, 0.42)) @ Matrix.Rotation(0.8, 4, 'Z') @ Matrix.Rotation(math.radians(14), 4, 'X') @ Matrix.Rotation(math.radians(9), 4, 'Y')
    add(put(box(1.0, 1.0, 1.0), (0, 0, -0.5)), 'button_a', bevel=0.09, segments=3, at=m)
    pips = {1: [(0, 0)], 3: [(-0.26, -0.26), (0, 0), (0.26, 0.26)], 5: [(-0.26, -0.26), (0, 0), (0.26, 0.26), (-0.26, 0.26), (0.26, -0.26)], 2: [(-0.24, 0.24), (0.24, -0.24)], 4: [(-0.26, -0.26), (0.26, 0.26), (-0.26, 0.26), (0.26, -0.26)]}
    for n, way in ((5, (0, 0, 1)), (3, (0, -1, 0)), (2, (1, 0, 0)), (1, (-1, 0, 0)), (4, (0, 1, 0))):
        f = facing(Vector(way) * 0.497, way, (0, 1, 0) if way[2] else (0, 0, 1))
        for x, y in pips[n]:
            add(put(ball(0.085, n=12, m=6), (x, y, 0), scale=(1, 1, 0.16)), 'ivory', smooth=80, at=m @ f)
    # a ring with a stone: somebody still looks for it
    m = Matrix.Translation(on(0.2, 24.9, 0.62)) @ Matrix.Rotation(-0.5, 4, 'Z') @ Matrix.Rotation(math.radians(-14), 4, 'X')
    add(ring_of([m @ Vector((0.68 * math.cos(TAU * k / 36), 0, 0.68 * math.sin(TAU * k / 36))) for k in range(36)], 0.085, 9, 0.7), 'gold', smooth=80)
    add(put(lathe([(0.10, 0.0), (0.17, 0.08), (0.22, 0.16), (0.20, 0.18)], 14), (0, 0, 0.70)), 'gold', smooth=30, at=m)
    add(put(lathe([(0.02, 0.0), (0.235, 0.19), (0.22, 0.25), (0.13, 0.32), (0.01, 0.325)], 8), (0, 0, 0.76)), 'gem', smooth=5, at=m)
    # a fountain pen, stuck in the sand by its nib
    m = Matrix.Translation(on(-8.3, 32.6, 0.0)) @ Matrix.Rotation(1.0, 4, 'Z') @ Matrix.Rotation(math.radians(38), 4, 'X')
    add(lathe([(0.012, -0.55), (0.10, -0.15), (0.17, 0.10), (0.20, 0.12)], 12, squash=0.6), 'gold', smooth=60, at=m)
    add(lathe([(0.19, 0.10), (0.20, 0.15), (0.24, 0.75), (0.31, 0.80), (0.33, 1.2), (0.345, 3.0), (0.32, 4.3), (0.26, 4.85), (0.10, 5.0), (0.01, 5.0)], 20), 'pen', smooth=40, at=m)
    for z, r in ((0.80, 0.325), (3.02, 0.352), (3.12, 0.352), (4.86, 0.27)):
        add(lathe([(r, -0.04), (r + 0.012, 0), (r, 0.04)], 20), 'gold', smooth=60, at=m @ Matrix.Translation((0, 0, z)))
    # a rubber duck that did not float in the end
    m = Matrix.Translation(on(-0.6, 46.5, 0.62)) @ Matrix.Rotation(math.radians(28), 4, 'Z') @ Matrix.Rotation(math.radians(16), 4, 'Y')
    bm = ball(0.95, 1.25, 0.72, 26, 16)
    for v in bm.verts:
        t = between(0.3, 1.25, v.co.y)
        v.co.z += 0.55 * t * t
        v.co.x *= 1 - 0.45 * t
    add(bm, 'duck', smooth=180, at=m)
    add(put(ball(0.62, n=22, m=14), (0, -0.62, 0.98)), 'duck', smooth=180, at=m)
    for s in (-1, 1):
        add(put(ball(0.20, 0.62, 0.36, 14, 10), (s * 0.86, 0.12, 0.12), (14, s * 12, 0)), 'duck', smooth=180, at=m)
        add(put(ball(0.10, n=12, m=8), (s * 0.32, -1.10, 1.16), scale=(0.8, 0.6, 1.2)), 'ink', smooth=180, at=m)
    add(put(ball(0.27, 0.34, 0.085, 14, 8), (0, -1.26, 0.90), (-8, 0, 0)), 'beak', smooth=180, at=m)
    add(put(ball(0.22, 0.26, 0.07, 14, 8), (0, -1.20, 0.80), (12, 0, 0)), 'beak', smooth=180, at=m)
    # a bulb that burns on by itself
    m = Matrix.Translation(on(-7.0, 45.5, 0.55)) @ Matrix.Rotation(-0.9, 4, 'Z') @ Matrix.Rotation(math.radians(64), 4, 'X')
    add(lathe([(0.30, -0.65), (0.36, -0.45), (0.62, 0.0), (0.74, 0.42), (0.66, 0.80), (0.40, 1.06), (0.01, 1.15)], 24), 'bulb', smooth=80, at=m)
    add(lathe([(0.05, -1.32), (0.16, -1.26), (0.29, -1.16), (0.31, -1.10), (0.28, -1.05), (0.31, -1.0), (0.28, -0.95), (0.31, -0.90), (0.28, -0.85), (0.31, -0.80), (0.33, -0.62), (0.30, -0.60)], 20), 'silver', smooth=40, at=m)
    # a paper clip and a safety pin
    m = Matrix.Translation(on(4.9, 26.2, 0.10)) @ Matrix.Rotation(0.4, 4, 'Z') @ Matrix.Rotation(math.radians(12), 4, 'X')
    clip = [(-0.30, -0.7), (-0.30, 0.55), (-0.15, 0.80), (0.10, 0.80), (0.25, 0.55), (0.25, -0.80), (0.10, -1.05), (-0.10, -1.05), (-0.20, -0.85), (-0.20, 0.35), (-0.10, 0.55), (0.05, 0.55), (0.15, 0.35), (0.15, -0.55)]
    add(tube(smooth_line([m @ Vector((x, y, 0.05 * (i > 9))) for i, (x, y) in enumerate(clip)], 4), 0.035, 7), 'steel', smooth=80)
    m = Matrix.Translation(on(9.0, 38.0, 0.12)) @ Matrix.Rotation(1.2, 4, 'Z') @ Matrix.Rotation(math.radians(9), 4, 'X')
    add(tube(smooth_line([m @ Vector(v) for v in ((-0.18, 1.2, 0), (-0.18, -0.9, 0), (-0.10, -1.15, 0), (0.06, -1.15, 0), (0.14, -0.95, 0), (0.0, -0.95, 0.04), (0.04, -0.7, 0.03), (0.42, 1.05, 0.02))], 5), 0.04, 7), 'steel', smooth=80)
    add(put(box(0.55, 0.42, 0.20), (0.04, 1.15, -0.10)), 'steel', bevel=0.07, segments=2, at=m)
    palm(p, add)


def palm(p, add):
    """What stands on the stack: a beach for one, with a palm."""
    top = at(-5.2, 1.02, 40.4)
    bm = ball(1.25, 1.15, 0.24, 28, 12)
    for v in bm.verts:
        a = math.atan2(v.co.y, v.co.x)
        k = 1 + 0.10 * math.sin(3 * a + 1) + 0.06 * math.sin(5 * a)
        v.co.x *= k
        v.co.y *= k
    add(bm, 'beach', smooth=80, at=Matrix.Translation(top + Vector((0, 0, -0.03))))
    foot = top + Vector((0.18, 0.12, 0.05))
    line = smooth_line([foot, foot + Vector((-0.10, -0.02, 0.6)), foot + Vector((-0.42, -0.06, 1.35)), foot + Vector((-0.92, -0.10, 2.05))], 7)
    for i, (a, b) in enumerate(zip(line, line[1:])):
        r = 0.135 - 0.0030 * i
        way = (b - a).normalized()
        add(lathe([(r * 0.90, 0), (r * 1.10, (b - a).length * 0.85), (r * 1.02, (b - a).length)], 10), 'bark', smooth=40, at=kit.toward(a, b))
    crown = line[-1]
    rng = random.Random(6)
    for k in range(9):
        a = TAU * k / 9 + 0.2
        way = Vector((math.cos(a), math.sin(a), 0))
        side = Vector((-way.y, way.x, 0))
        long = rng.uniform(1.05, 1.35)
        lift = rng.uniform(0.15, 0.50)
        spine = [crown + way * (long * t) + Vector((0, 0, lift * math.sin(math.pi * min(1, t * 1.15)) - 0.75 * t * t)) for t in np.linspace(0, 1, 12)]
        add(tube(spine, [0.028 - 0.0021 * i for i in range(12)], 5), 'frond', smooth=70)
        for i in range(1, 12):
            t = i / 11
            w = 0.36 * math.sin(math.pi * min(1, 0.16 + 0.80 * t)) ** 0.7
            ahead = (spine[i] - spine[i - 1]).normalized()
            for s in (-1, 1):
                root0, root1 = spine[i - 1], spine[i - 1].lerp(spine[i], 0.86)
                tip = root1 + side * (s * w) + ahead * (0.42 * w) - Vector((0, 0, 0.32 * w))
                mid = root0.lerp(tip, 0.5) + Vector((0, 0, 0.05 * w))
                bm = bmesh.new()
                q = [bm.verts.new(v) for v in (root0, root1, tip, mid)]
                bm.faces.new((q[0], q[1], q[2], q[3]))
                bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=0.012)
                add(bm, 'frond', smooth=30)
    for k in range(4):
        a = TAU * k / 4 + 0.5
        add(put(ball(0.095, 0.095, 0.115, 12, 8), crown + Vector((0.10 * math.cos(a), 0.10 * math.sin(a), -0.09))), 'nut', smooth=80)
    # a flag of a shirt, and a chest that nobody came for
    q = top + Vector((-0.62, -0.45, 0.10))
    m = Matrix.Translation(q) @ Matrix.Rotation(0.6, 4, 'Z')
    add(put(box(0.42, 0.28, 0.20), (0, 0, 0)), 'bark', bevel=0.012, at=m)
    add(put(tube([(-0.21, 0, 0), (0.21, 0, 0)], 0.142, 12), (0, 0, 0.20)), 'bark', smooth=40, at=m)
    for x in (-0.15, 0.15):
        add(put(tube([(x - 0.02, 0, 0), (x + 0.02, 0, 0)], 0.150, 12), (0, 0, 0.20)), 'gold', smooth=40, at=m)
        add(put(box(0.04, 0.296, 0.205), (x, 0, 0)), 'gold', at=m)
    add(put(box(0.07, 0.02, 0.09), (0, -0.15, 0.13)), 'gold', bevel=0.006, at=m)


def lost_views(folder, mark, mesh):
    atlas.shots(folder, mark, 'lost', (('watch', at(-3.0, -2.6, 12.6), at(-3.6, bed(-3.75, 17.2) + 0.9, 17.2), 35), ('spoon', at(1.0, -2.0, 9.5), at(3.0, -5.4, 14.2), 30), ('tooth', at(3.4, -3.0, 18.5), at(7.0, -4.8, 23.1), 32), ('coins', at(-1.0, -4.0, 18.0), at(-0.6, -9.0, 23.5), 26),
                                        ('duck', at(0.6, -8.0, 42.5), at(-0.6, -11.4, 46.5), 32), ('palm', at(-2.8, 1.8, 36.0), at(-5.2, 1.7, 40.4), 38)), 4.0)


if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--') + 1:]
    look = os.environ.get('LOOK') and os.path.abspath(os.environ['LOOK'])
    which = args[1:] or ['land', 'lost']
    if 'land' in which:
        atlas.run(lambda assets: land(assets, look, bool(os.environ.get('ONLY'))))
    if 'lost' in which:
        atlas.run(lambda assets: atlas.build('sunk', lost, assets, 34000, 2048, 1.6, {}, lost_views, margin=0.0022))
