"""What the fish are made up of: bodies along a line, plates, wires, buttons, stitches, eyes. A fish is built two units long, its nose at y = -1,
its left at +X, and is made as small as it is at the end."""
import math

import bmesh
import numpy as np
from mathutils import Matrix, Vector

import kit
import rigs
from kit import ball, between, dye, lathe, oval, place, put, rings, slab, tube

TAU = 2 * math.pi


class Body:
    """A skin round a line from nose to tail. stations: (y, height of its middle, half its breadth, half its height)."""

    def __init__(self, stations, n=20, steps=3, power=2.0, flat=0.0):
        self.rows = np.array(stations, float)
        self.n, self.steps, self.power, self.flat = n, steps, power, flat

    def at(self, y):
        """Middle, half breadth and half height there, through the stations smoothly."""
        q = self.rows
        y = min(max(y, q[0][0]), q[-1][0])
        i = min(max(int(np.searchsorted(q[:, 0], y)) - 1, 0), len(q) - 2)
        a, b, c, d = q[max(i - 1, 0)], q[i], q[i + 1], q[min(i + 2, len(q) - 1)]
        t = (y - b[0]) / max(c[0] - b[0], 1e-9)
        # slopes by the distance between stations, or a long step swings over
        m0 = (c - a) / max(c[0] - a[0], 1e-9) * (c[0] - b[0])
        m1 = (d - b) / max(d[0] - b[0], 1e-9) * (c[0] - b[0])
        row = (2 * t ** 3 - 3 * t * t + 1) * b + (t ** 3 - 2 * t * t + t) * m0 + (3 * t * t - 2 * t ** 3) * c + (t ** 3 - t * t) * m1
        return row[1], max(row[2], 1e-3), max(row[3], 1e-3)

    def on(self, y, angle, out=0.0):
        """A place on the skin, by its height as an angle in degrees: 0 is its left side, 90 its back; and which way is out."""
        def spot(y, a):
            z, hx, hz = self.at(y)
            c, s = math.cos(a), math.sin(a)
            p = 2 / self.power
            return Vector((hx * math.copysign(abs(c) ** p, c), y, z + hz * math.copysign(abs(s) ** p, s)))
        a = math.radians(angle)
        here = spot(y, a)
        along, up = spot(y + 0.01, a) - spot(y - 0.01, a), spot(y, a + 0.02) - spot(y, a - 0.02)
        normal = up.cross(along).normalized()
        if normal.dot(here - Vector((0, y, self.at(y)[0]))) < 0:
            normal = -normal
        return here + normal * out, normal

    def level(self, y, z, out=0.0):
        """The same by a height."""
        middle, _, hz = self.at(y)
        s = max(-1.0, min(1.0, (z - middle) / hz))
        return self.on(y, math.degrees(math.asin(math.copysign(abs(s) ** (self.power / 2), s))), out)

    def skin(self, start=None, end=None, grow=0.0, caps=True, more=None):
        q = self.rows
        start, end = q[0][0] if start is None else start, q[-1][0] if end is None else end
        ys = sorted({start, end} | {y for y in (more or []) if start < y < end}
                    | {a + (b - a) * k / self.steps for a, b in zip(q[:, 0], q[1:, 0]) for k in range(self.steps) if start < a + (b - a) * k / self.steps < end})
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        rows = []
        for y in ys:
            z, hx, hz = self.at(y)
            row = []
            for p in oval(hx + grow, hz + grow, 0, self.n, self.power):
                v = bm.verts.new((p.x, y, z + p.y))
                v[own] = Vector((math.acos(max(-1, min(1, p.y / (hz + grow)))) / math.pi, y, 0))
                row.append(v)
            rows.append(row)
        for low, high in zip(rows, rows[1:]):
            for i in range(self.n):
                j = (i + 1) % self.n
                bm.faces.new((low[i], high[i], high[j], low[j]))
        if caps:
            for row in (rows[0], rows[-1]):
                middle = bm.verts.new(sum((v.co for v in row), Vector()) / self.n)
                middle[own] = row[0][own]
                for i in range(self.n):
                    bm.faces.new((row[i], row[(i + 1) % self.n], middle))
        return bm


def facing(where, normal, up=(0, 0, 1), scale=1.0):
    """Takes what stands on z = 0 onto a skin: +Z out of it, +Y as near to `up` as it goes."""
    normal = Vector(normal).normalized()
    up = Vector(up)
    up = (up - normal * up.dot(normal)).normalized()
    side = up.cross(normal)
    m = Matrix((side, up, normal)).transposed().to_4x4()
    return Matrix.Translation(where) @ m @ Matrix.Scale(scale, 4)


def smooth_line(points, steps=6):
    return [Vector(p) for p in _through(points, steps)]


def _through(points, steps):
    q = [np.array(p, float) for p in points]
    out = []
    for i in range(len(q) - 1):
        a, b, c, d = q[max(i - 1, 0)], q[i], q[i + 1], q[min(i + 2, len(q) - 1)]
        for k in range(steps):
            t = k / steps
            out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return out + [q[-1]]


def plate(outline, thick=0.03, crown=0.0):
    """A plate in the middle plane by its outline in (y, z), thicker in its middle by crown; it has points inside, so it bends."""
    outline = [Vector((y, z)) for y, z in outline]
    middle = sum(outline, Vector((0, 0))) / len(outline)
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')

    def vertex(p, x):
        v = bm.verts.new((x, p.x, p.y))
        v[own] = Vector((p.x, p.y, 0))
        return v

    sides = []
    for s in (1, -1):
        loops = []
        for k, high in ((1.0, 0.0), (0.72, 0.62), (0.38, 0.92)):
            loops.append([vertex(middle + (p - middle) * k, s * (thick / 2 + crown * high)) for p in outline])
        tip = vertex(middle, s * (thick / 2 + crown))
        n = len(outline)
        for a, b in zip(loops, loops[1:]):
            for i in range(n):
                bm.faces.new((a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]))
        for i in range(n):
            bm.faces.new((loops[-1][i], loops[-1][(i + 1) % n], tip))
        sides.append(loops[0])
    n = len(outline)
    for i in range(n):
        bm.faces.new((sides[0][i], sides[1][i], sides[1][(i + 1) % n], sides[0][(i + 1) % n]))
    return bm


def outline(points, steps=5):
    """A smooth closed outline; one given twice is a corner."""
    runs, run = [], [points[0]]
    for p in list(points[1:]) + [points[0]]:
        if p == run[-1]:
            runs.append(run)
            run = [p]
        else:
            run.append(p)
    runs.append(run)
    out = []
    for run in runs:
        line = _through(run, steps) if len(run) > 2 else [np.array(p, float) for p in run]
        out += [tuple(p) for p in line[:-1]]
    return out


def button(r, thick=0.30, n=16):
    """A button on z = 0, its rim raised."""
    t = r * thick
    return lathe([(r * 0.86, 0.0), (r, t * 0.45), (r * 0.97, t * 0.95), (r * 0.84, t), (r * 0.70, t * 0.62), (r * 0.02, t * 0.55)], n)


def sewn(p, where, normal, r, material, bone, thread='thread', up=(0, 0, 1), turn=0.0, mirror=True, n=14, thick=0.30, holes=True):
    """A button sewn on, four holes and a cross of thread."""
    m = facing(where, normal, up) @ Matrix.Rotation(math.radians(turn), 4, 'Z')
    p.add(button(r, thick, n), material, bone, smooth=50, at=m, mirror=mirror)
    if holes:
        z = r * thick * 0.60
        for k in range(4):
            a = TAU * (k + 0.5) / 4
            p.add(put(kit.ball(r * 0.12, n=6, m=3), (r * 0.27 * math.cos(a), r * 0.27 * math.sin(a), z), scale=(1, 1, 0.35)), 'hole', bone, at=m, mirror=mirror)
        for k in range(2):
            a = TAU * (k + 0.5) / 4
            x, y = r * 0.27 * math.cos(a), r * 0.27 * math.sin(a)
            p.add(tube([(x, y, z), (0.3 * x, 0.3 * y, z + r * (0.07 + 0.05 * k)), (-x, -y, z)], r * 0.055, 5), thread, bone, at=m, mirror=mirror)


def stitches(p, line, long, material='thread', bone=None, wide=0.012, gap=0.6, mirror=True, out=None):
    """Short threads along a line. out: which way they lie on top, by place."""
    line = [Vector(q) for q in line]
    lengths = [0.0]
    for a, b in zip(line, line[1:]):
        lengths.append(lengths[-1] + (b - a).length)

    def spot(s):
        i = min(max(int(np.searchsorted(lengths, s)) - 1, 0), len(line) - 2)
        t = (s - lengths[i]) / max(lengths[i + 1] - lengths[i], 1e-9)
        return line[i].lerp(line[i + 1], t)
    count = max(1, int(lengths[-1] / (long * (1 + gap))))
    step = lengths[-1] / count
    for k in range(count):
        a, b = spot(step * (k + 0.5) - long / 2), spot(step * (k + 0.5) + long / 2)
        middle = (a + b) / 2
        if out is not None:
            middle = middle + out(middle) * wide * 0.8
        p.add(tube([a, middle, b], [wide * 0.6, wide, wide * 0.6], 5), material, bone, mirror=mirror)


def bead_eye(p, where, normal, r, bone, white='pearl', black='jet', ring=None, up=(0, 0, 1), look=(-0.25, 0.1)):
    """A bead with a black pupil, in a ring if it is given a stuff."""
    m = facing(where, normal, up)
    p.add(put(ball(r, n=14, m=8), (0, 0, r * 0.15), scale=(1, 1, 0.75)), white, bone, smooth=180, at=m, mirror=True)
    p.add(put(ball(r * 0.55, n=12, m=6), (look[0] * r, look[1] * r, r * 0.62), scale=(1, 1, 0.55)), black, bone, smooth=180, at=m, mirror=True)
    if ring:
        p.add(kit.ring_of([(r * 1.12 * math.cos(TAU * i / 16), r * 1.12 * math.sin(TAU * i / 16), r * 0.10) for i in range(16)], r * 0.17, 6), ring, bone, at=m, mirror=True)


def rivet(p, where, normal, r, material, bone, mirror=True):
    p.add(lathe([(r, 0), (r * 0.9, r * 0.35), (r * 0.5, r * 0.62), (0.01 * r, r * 0.7)], 7), material, bone, smooth=60, at=facing(where, normal), mirror=mirror)


def hung(spec, bones):
    """Who carries what of the body: a function of a place, for a fish of two units."""
    half = spec['long'] / 2
    middle = (0.5 - spec['origin']) * spec['long']
    return lambda p: rigs.carried(spec, bones, p.y * half + middle)


def gear(r, hole, teeth, thick):
    """A gear on z = 0."""
    n = teeth * 4
    loop = []
    for i in range(n):
        a = TAU * i / n
        reach = r if i % 4 in (1, 2) else r * 0.80
        loop.append((reach * math.cos(a), reach * math.sin(a)))
    inner = [(hole * math.cos(TAU * i / n), hole * math.sin(TAU * i / n)) for i in range(n)]
    return rings([[(x, y, 0) for x, y in loop], [(x, y, thick) for x, y in loop], [(x, y, thick) for x, y in inner], [(x, y, 0) for x, y in inner]], close=True)
