"""blender ... room.py -- <assets folder> [quick folder]: the packing room, a tiled box in a wooden one.

Everything here is told in the game's own axes, about the middle of the floor: x to the east, y up, z to the south. The numbers are
those of rules.Room. A mesh's material says what it is of: tile_<side>, lacquer, plate, tea, pine, stencil.
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
from mathutils import Matrix, Vector

import kit

HALF, HEIGHT, WALL = 13.0, 16.0, 1.0
SIDES = {'floor': (0, -1, 0), 'ceiling': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0)}
MIDDLE = Vector((0, HEIGHT / 2, 0))
OUT = Matrix(((-1, 0, 0, 0), (0, 0, 1, 0), (0, 1, 0, 0), (0, 0, 0, 1)))
rng = random.Random(6)


class Made:
    """Faces with their places in a picture."""

    def __init__(self, name, material):
        self.name, self.material = name, material
        self.bm = bmesh.new()
        self.uv = self.bm.loops.layers.uv.new('UVMap')

    def face(self, points, uvs, smooth=False):
        face = self.bm.faces.new([self.bm.verts.new(p) for p in points])
        for loop, uv in zip(face.loops, uvs):
            loop[self.uv].uv = uv
        face.smooth = smooth
        return face

    def quad(self, middle, right, up, uv0=(0, 0), uv1=(1, 1)):
        """Seen from where right x up points to."""
        m, r, u = Vector(middle), Vector(right), Vector(up)
        self.face([m - r - u, m + r - u, m + r + u, m - r + u], [uv0, (uv1[0], uv0[1]), uv1, (uv0[0], uv1[1])])

    def done(self):
        if self.bm.faces and any(f.smooth for f in self.bm.faces):
            bmesh.ops.remove_doubles(self.bm, verts=self.bm.verts, dist=1e-5)
        self.bm.transform(OUT)
        self.bm.normal_update()
        mesh = bpy.data.meshes.new(self.name)
        self.bm.to_mesh(mesh)
        self.bm.free()
        mesh.materials.append(kit.slot(self.material))
        obj = bpy.data.objects.new(self.name, mesh)
        bpy.context.scene.collection.objects.link(obj)
        return obj


def axes(side):
    """How a side lies: down, and the two ways along it so that what is painted on it stands upright where it can."""
    down = Vector(SIDES[side])
    if down.y:
        right = Vector((1, 0, 0))
        up = Vector((0, 0, -1)) if down.y < 0 else Vector((0, 0, 1))
    else:
        up = Vector((0, 1, 0))
        right = up.cross(-down)
    return down, right, up


def reach(v):
    return HEIGHT / 2 if abs(v.y) > 0.5 else HALF


def side(name):
    down, right, up = axes(name)
    m = Made('side_' + name, 'tile_' + name)
    a, b = reach(right), reach(up)
    m.quad(MIDDLE + down * reach(down), right * a, up * b, (-a / 4, -b / 4), (a / 4, b / 4))
    return m.done()


def cover():
    """Three by three by one, lying, its middle the origin. The picture has the lid at its left top and a side under it."""
    m = Made('cover', 'lacquer')
    e = 0.035
    big, low = 1.5 - e, 0.5
    for s in (1, -1):
        m.quad((0, s * low, 0), (big, 0, 0), (0, 0, -s * big), (0.01, 0.26), (0.74, 0.99))
    for turn in range(4):
        r = Matrix.Rotation(math.radians(90 * turn), 3, 'Y')
        m.quad(r @ Vector((0, 0, 1.5)), r @ Vector((big, 0, 0)), Vector((0, low - e, 0)), (0.01, 0.005), (0.74, 0.245))
        for s in (1, -1):
            # the edges, turned over in gold
            p = [r @ Vector(q) for q in ((-big, s * (low - e), 1.5), (big, s * (low - e), 1.5), (big, s * low, big), (-big, s * low, big))]
            m.face(p if s > 0 else p[::-1], [(0.02, 0.990), (0.7, 0.990), (0.7, 0.9945), (0.02, 0.9945)][:: s])
        p = [r @ Vector(q) for q in ((big, -(low - e), 1.5), (1.5, -(low - e), big), (1.5, low - e, big), (big, low - e, 1.5))]
        m.face(p, [(0.02, 0.990), (0.02, 0.9945), (0.2, 0.9945), (0.2, 0.990)])
        for s in (1, -1):
            p = [r @ Vector(q) for q in ((big, s * (low - e), 1.5), (1.5, s * (low - e), big), (big, s * low, big))]
            m.face(p if s > 0 else p[::-1], [(0.02, 0.991), (0.03, 0.991), (0.02, 0.994)])
    return m.done()


def edges():
    """The twelve where two sides meet: both the bar of lacquer and the tube in it."""
    out = []
    names = list(SIDES)
    for i, one in enumerate(names):
        for other in names[i + 1:]:
            a, b = Vector(SIDES[one]), Vector(SIDES[other])
            if abs(a.dot(b)) > 0.5:
                continue
            along = a.cross(b)
            length = reach(along) - 0.02
            corner = MIDDLE + a * reach(a) + b * reach(b)
            # off side one, off side two
            at = lambda u, v, t: corner - b * u - a * v + along * t
            bar = Made(f'bar_{one}_{other}', 'lacquer')
            shape = [((0.46, 0.0), (0.46, 0.05), 0.755, 0.765), ((0.46, 0.05), (0.13, 0.085), 0.77, 0.98), ((0.13, 0.085), (0.085, 0.13), 0.755, 0.765), ((0.085, 0.13), (0.05, 0.46), 0.98, 0.77),
                     ((0.05, 0.46), (0.0, 0.46), 0.765, 0.755)]
            tiles = 2 * length / 1.3
            n = max(1, round(tiles))
            for (p, q, u0, u1) in shape:
                for k in range(n):
                    t0, t1 = -length + 2 * length * k / n, -length + 2 * length * (k + 1) / n
                    bar.face([at(*p, t0), at(*p, t1), at(*q, t1), at(*q, t0)], [(u0, k), (u0, k + 1), (u1, k + 1), (u1, k)])
            out.append(bar.done())
            tube = Made(f'tube_{one}_{other}', 'tea')
            r, c = 0.050, 0.150
            for k in range(12):
                w0, w1 = 2 * math.pi * k / 12, 2 * math.pi * (k + 1) / 12
                p0, p1 = (c + r * math.cos(w0), c + r * math.sin(w0)), (c + r * math.cos(w1), c + r * math.sin(w1))
                tube.face([at(*p0, -length), at(*p0, length), at(*p1, length), at(*p1, -length)], [(k / 12, 0), (k / 12, 1), ((k + 1) / 12, 1), ((k + 1) / 12, 0)], True)
            out.append(tube.done())
    return out


def plate():
    """A panel's face, standing on y = 0, its picture the right way up for who looks at it with -z up."""
    m = Made('plate', 'plate')
    m.quad((0, 0.060, 0), (1.17, 0, 0), (0, 0, -1.17), (0.03, 0.03), (0.97, 0.97))
    return m.done()


def outside():
    """The great crate: boards across each side, posts, rails and a brace; and what is stencilled on them."""
    wood = Made('outside', 'pine')
    ink = Made('stencils', 'stencil')
    big, low, high = HALF + WALL, -WALL, HEIGHT + WALL

    def beam(middle, along, across, out, length, wide, thick):
        """A board with its six faces, its grain along it; a little askew as boards are."""
        l, w, t = Vector(along) * length / 2, Vector(across) * wide / 2, Vector(out) * thick / 2
        m = Vector(middle)
        shift = (rng.random(), rng.random())
        for n, r, u, span, high_ in ((t, w, l, wide, length), (w, -t, l, thick, length), (-w, t, l, thick, length), (l, w, -t, wide, thick), (-l, w, t, wide, thick)):
            v = (span / 2, high_ / 2) if high_ == length else (high_ / 2, span / 2)
            wood.quad(m + n, r, u, shift, (shift[0] + v[0], shift[1] + v[1]))

    walls = [('north', big, (high - low) / 2, (high + low) / 2), ('south', big, (high - low) / 2, (high + low) / 2), ('west', big, (high - low) / 2, (high + low) / 2),
             ('east', big, (high - low) / 2, (high + low) / 2), ('ceiling', big, big, 0.0)]
    for name, half, tall, middle in walls:
        down, right, up = axes(name)
        # seen from outside
        right = -right
        far = high if name == 'ceiling' else big
        centre = Vector((0, middle, 0)) if name != 'ceiling' else Vector((0, 0, 0))
        face = centre + down * far if name != 'ceiling' else Vector((0, high, 0))
        rows = int(2 * tall)
        for i in range(rows):
            y = -tall + 1.0 * (i + 0.5) * (2 * tall / rows)
            # each row of two boards that meet somewhere
            cut = rng.uniform(-0.35, 0.35) * half
            for a, b in ((-half, cut), (cut, half)):
                beam(face + right * (a + b) / 2 + up * y + down * (0.06 + rng.uniform(-0.012, 0.012)), right, up, down, b - a - 0.03, 2 * tall / rows - 0.05 + rng.uniform(-0.012, 0.008), 0.12)
        edge = 1.5
        for s in (1, -1):
            beam(face + right * s * (half - edge / 2 + 0.24) + down * 0.24, up, right, down, 2 * tall + 0.48, edge, 0.26)
            beam(face + up * s * (tall - edge / 2 + (0.24 if name == 'ceiling' or s > 0 else 0.0)) + down * 0.22, right, up, down, 2 * half - 2 * edge + 0.5, edge, 0.24)
        # two uprights beside the door, or beside the arrows on top
        for s in (1, -1):
            beam(face + right * s * half * 0.36 + down * 0.21, up, right, down, 2 * tall - 2 * edge + 0.3, 1.1, 0.22)
            foot, head = Vector((s * half * 0.41, -tall + edge)), Vector((s * (half - edge), tall - edge))
            run = head - foot
            slope = (right * run.x + up * run.y).normalized()
            beam(face + right * (foot.x + head.x) / 2 + up * (foot.y + head.y) / 2 + down * 0.17, slope, down.cross(slope), down, run.length - 0.4, 1.0, 0.16)
        off = face + down * 0.135
        if name == 'ceiling':
            for s in (1, -1):
                ink.quad(off + up * s * 6.5, right * 3.6, up * 3.6, (0, 0.5), (0.5, 1.0))
        else:
            ink.quad(off + up * 3.0, right * 4.0, up * 4.0, (0, 0.5), (0.5, 1.0))
            ink.quad(off - right * 9.0 - up * 3.2 + down * 0.0, right * 2.3, up * 2.3, (0.5, 0.5), (1.0, 1.0))
            ink.quad(off + right * 9.0 - up * 4.4 + down * 0.0, right * 2.6, up * 1.3, (0.0, 0.25), (0.5, 0.5))
    return [wood.done(), ink.done()]


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    kit.fresh()
    objects = [side(name) for name in SIDES] + [cover(), plate(), *edges(), *outside()]
    print('LOOK', len(objects), 'meshes', sum(len(p.vertices) - 2 for o in objects for p in o.data.polygons), 'triangles')
    os.makedirs(f'{args[0]}/es/sources', exist_ok=True)
    kit.select(objects)
    bpy.ops.export_scene.gltf(filepath=f'{args[0]}/es/sources/room.glb', export_format='GLB', export_yup=True, export_apply=False, use_selection=True, export_animations=False,
                              export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True, export_normals=True, export_tangents=False)


main()
