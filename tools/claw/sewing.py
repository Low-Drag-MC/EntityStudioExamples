"""How a toy is sewn: places on a skin, stitches along it, patches laid on it, eyes, and the maker's ribbon."""
import math

from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree

from kit import ball, dye, lathe, place, put, rings, toward, tube

import bmesh

dye('thread', (0.75, 0.70, 0.60), rough=0.7, kind='cloth', bump=0.2, clear=True)
dye('dark_thread', (0.030, 0.022, 0.026), rough=0.7, kind='cloth', bump=0.2, clear=True)
dye('pupil', (0.006, 0.005, 0.007), edge=(0.02, 0.02, 0.03), rough=0.06, bump=0.0, clear=True)
dye('glint', (0.95, 0.95, 0.92), rough=0.2, kind='glow', glow=0.35, bump=0.0)
dye('ribbon', (0.800, 0.040, 0.060), rough=0.4, kind='cloth', bump=0.15, scale=2.0)
dye('ribbon_print', (0.90, 0.86, 0.76), rough=0.5, bump=0.0)


class Skin:
    """A surface to lay things on, taken before it is given away to the parts."""

    def __init__(self, *forms):
        whole = bmesh.new()
        for bm in forms:
            bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
            verts = [whole.verts.new(v.co) for v in bm.verts]
            bm.verts.index_update()
            for face in bm.faces:
                try:
                    whole.faces.new([verts[v.index] for v in face.verts])
                except ValueError:
                    pass
        whole.normal_update()
        bmesh.ops.triangulate(whole, faces=whole.faces)
        self.tree = BVHTree.FromBMesh(whole)
        whole.free()

    def ray(self, start, way):
        place_, normal, _, _ = self.tree.ray_cast(Vector(start), Vector(way).normalized())
        return place_, normal

    def front(self, x, z):
        """Where one meets it from before."""
        return self.ray((x, -9, z), (0, 1, 0))

    def round(self, angle, z, x=0.0, y=0.0):
        """Where one meets it on the way out... from outside, looking at an axis through (x, y). 0 is the front, 90 its left."""
        a = math.radians(angle)
        out = Vector((math.sin(a), -math.cos(a), 0))
        return self.ray(Vector((x, y, z)) + out * 9, -out)

    def near(self, p):
        place_, normal, _, _ = self.tree.find_nearest(Vector(p))
        return place_, normal


def even(points, step, close=False):
    """Points at even steps along a line."""
    points = [Vector(p) for p in points]
    if close:
        points.append(points[0])
    out, left = [points[0]], step
    for a, b in zip(points, points[1:]):
        long, gone = (b - a).length, 0.0
        while long - gone >= left:
            gone += left
            out.append(a.lerp(b, gone / max(long, 1e-9)))
            left = step
        left -= long - gone
    return out


def stitches(parts, skin, path, material, bone, long=0.062, gap=0.034, r=0.0105, lift=0.012, close=False, mirror=False, across=None):
    """Thread through a skin. across: how far each stitch leans off the line, for an overcast seam."""
    line = [skin.near(p) for p in path]
    steps = even([p for p, _ in line], long + gap, close)
    for i, a in enumerate(steps[:-1]):
        b = steps[i + 1]
        way = (b - a).normalized()
        a, up = skin.near(a)
        if across is not None:
            side = up.cross(way) * across
            start, end = a - side, a + side + way * long * 0.5
        else:
            start, end = a, a + way * long
        start, up0 = skin.near(start)
        end, up1 = skin.near(end)
        mid, up = skin.near((start + end) / 2)
        parts.add(tube([start - up0 * r * 0.6, mid + up * lift, end - up1 * r * 0.6], [r * 0.7, r, r * 0.7], 5), material, bone, smooth=80, mirror=mirror)


def disc(rx, rz, n=24, power=2.0):
    return [(rx * math.copysign(abs(math.cos(t)) ** (2 / power), math.cos(t)), rz * math.copysign(abs(math.sin(t)) ** (2 / power), math.sin(t)))
            for t in [2 * math.pi * i / n for i in range(n)]]


def patch(skin, outline, thick, frame=None, steps=(0.0, 0.35, 0.65, 0.88, 0.97, 1.0), puff=0.0, sunk=0.01):
    """Cloth laid on a skin. outline: (across, up) as seen along -Y of the frame, which stands before the skin."""
    frame = frame or Matrix.Identity(4)
    turn = frame.to_3x3()
    way = turn @ Vector((0, 1, 0))
    cx, cz = sum(x for x, _ in outline) / len(outline), sum(z for _, z in outline) / len(outline)
    loops = []
    for k in steps:
        loop = []
        for x, z in outline:
            p = frame @ Vector((cx + (x - cx) * max(k, 1e-3), 0, cz + (z - cz) * max(k, 1e-3)))
            hit, normal = skin.ray(p - way * 3, way)
            if hit is None:
                hit, normal = skin.near(p)
            high = -sunk if k == 1.0 else thick + puff * (1 - k * k)
            loop.append(hit + normal * high)
        loops.append(loop)
    bm = rings(list(reversed(loops)), caps=False)
    return bm


def facing(at, normal, turn=0.0):
    """A frame at a place with its -Y off the surface."""
    normal = Vector(normal).normalized()
    side = Vector((0, 0, 1)).cross(normal)
    side = side.normalized() if side.length > 1e-4 else Vector((1, 0, 0))
    up = normal.cross(side)
    m = Matrix((side, -normal, up)).transposed().to_4x4()
    return Matrix.Translation(at) @ m @ Matrix.Rotation(math.radians(turn), 4, 'Y')


def glass_eye(parts, skin, at, r, bone, iris=None, look=(0.0, 0.0), deep=0.55, mirror=True, glint=True, ring=0.62, normal=None):
    """A toy's eye of glass, on a skin near a place: a dome, black or with an iris, and the light in it."""
    p, out = skin.near(at)
    f = facing(p, normal or out)
    parts.add(put(ball(r, r * deep, r, 16, 10), (0, 0, 0)), iris or 'pupil', bone, at=f, smooth=180, mirror=mirror)
    x, z = look
    if iris:
        parts.add(ball(r * ring, r * 0.30, r * ring, 16, 8), 'pupil', bone, at=f @ place((x * r, -r * deep * 0.78, z * r)), smooth=180, mirror=mirror)
    if glint:
        for dx, dz, k in ((-0.30, 0.34, 0.20), (0.26, -0.28, 0.10)):
            high = r * deep * math.sqrt(max(0.0, 1 - dx * dx - dz * dz))
            for side in ((1, -1) if mirror else (1,)):
                g = f if side == 1 else Matrix.Scale(-1, 4, (1, 0, 0)) @ f
                # the light comes from one side for both eyes
                parts.add(ball(r * k, r * 0.10, r * k, 8, 6), 'glint', bone, at=g @ place(((x * 0.6 + dx * side) * r, -high - r * (0.10 if iris else 0.0), (z * 0.6 + dz) * r)), smooth=180)


def button(parts, at, out, r, material, bone, mirror=False, thread='thread'):
    """A button with four holes and its thread."""
    f = toward(at, Vector(at) + Vector(out))
    parts.add(lathe([(r * 0.8, -r * 0.10), (r, 0.0), (r, r * 0.14), (r * 0.86, r * 0.24), (r * 0.70, r * 0.16), (0.0005, r * 0.14)], 16), material, bone, at=f, smooth=50, mirror=mirror)
    for a in (45, 135):
        x, y = math.cos(math.radians(a)) * r * 0.28, math.sin(math.radians(a)) * r * 0.28
        parts.add(tube([(x, y, r * 0.10), (0, 0, r * 0.26), (-x, -y, r * 0.10)], [r * 0.07] * 3, 5), thread, bone, at=f, smooth=80, mirror=mirror)


def ribbon(parts, at, out, bone, wide=0.11, long=0.13):
    """The maker's ribbon, sewn into a seam: what Clutch calls its own."""
    f = facing(at, out)
    loop = [(0, 0.03), (0.012, -long * 0.6), (0.010, -long * 0.94), (0, -long), (-0.010, -long * 0.94), (-0.012, -long * 0.6), (0, 0.03)]
    outer = [[Vector((x, y, s)) for x, y in loop] for s in (-wide / 2, wide / 2)]
    parts.add(rings(outer), 'ribbon', bone, at=f, smooth=50)


def flaps(parts, skin, z, wide, high, count, thick, material, bone, frame=None, mirror=False, centre=0.0):
    """A row of round flaps of felt, hanging."""
    each = wide / count
    for i in range(count):
        x = centre - wide / 2 + each * (i + 0.5)
        outline = [(x + a * each * 0.54, z + (b * 0.5 if b < 0 else b * 0.45) * high) for a, b in disc(1, 1, 14, 2.4)]
        parts.add(patch(skin, outline, thick + 0.004 * (i % 2), frame, steps=(0.0, 0.62, 0.93, 1.0)), material, bone, smooth=60, mirror=mirror)
