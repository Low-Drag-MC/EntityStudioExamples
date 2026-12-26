"""What buildings and things are put together from. A model is made of pieces, each whole in itself: the game drops them in
place one after the other, and throws them about when it falls (dev/TabletopShader.java). Blocks here, z up, the front to -y."""
import contextlib
import math

import bmesh
import bpy
from mathutils import Matrix, Vector

import toys  # noqa: F401, for its dyes
from kit import Parts, ball, box, curved, dye, lathe, oval, place, put, rings, slab, spread, toward, tube

dye('beech', (0.640, 0.390, 0.175), vein=(0.47, 0.25, 0.09), edge=(0.86, 0.66, 0.40), dirt=(0.18, 0.08, 0.02), rough=0.52, kind='wood', bump=0.06, scale=2.4)
dye('oak', (0.300, 0.140, 0.052), vein=(0.17, 0.066, 0.020), edge=(0.55, 0.33, 0.16), dirt=(0.07, 0.025, 0.008), rough=0.55, kind='wood', bump=0.10, scale=2.0)
dye('match', (0.720, 0.510, 0.290), vein=(0.54, 0.34, 0.16), edge=(0.88, 0.71, 0.48), rough=0.65, kind='wood', bump=0.10, scale=3.0)
dye('sulphur', (0.560, 0.030, 0.022), vein=(0.40, 0.016, 0.014), edge=(0.80, 0.24, 0.18), rough=0.85, bump=0.5, scale=3.0)
dye('burnt', (0.030, 0.026, 0.024), edge=(0.12, 0.11, 0.10), rough=0.95, bump=0.6, scale=3.0)
dye('yellow', (0.880, 0.500, 0.050), vein=(0.72, 0.36, 0.03), edge=(1.0, 0.80, 0.40), dirt=(0.24, 0.10, 0.01), rough=0.32, wear=0.5, bump=0.03)
dye('green', (0.045, 0.240, 0.075), vein=(0.030, 0.170, 0.050), edge=(0.30, 0.52, 0.28), dirt=(0.010, 0.050, 0.016), rough=0.32, wear=0.5, bump=0.03)
dye('sky', (0.160, 0.420, 0.620), vein=(0.11, 0.33, 0.52), edge=(0.50, 0.70, 0.82), dirt=(0.03, 0.09, 0.14), rough=0.32, wear=0.5, bump=0.03)
dye('cream', (0.820, 0.700, 0.480), vein=(0.70, 0.56, 0.34), edge=(0.95, 0.88, 0.72), dirt=(0.28, 0.19, 0.09), rough=0.40, wear=0.5, bump=0.03)
dye('brass', (0.880, 0.500, 0.110), vein=(0.66, 0.33, 0.055), edge=(1.0, 0.84, 0.46), dirt=(0.20, 0.09, 0.02), rough=0.22, metal=0.9, bump=0.03)
dye('tin', (0.560, 0.580, 0.600), vein=(0.44, 0.46, 0.48), edge=(0.86, 0.88, 0.90), dirt=(0.14, 0.15, 0.16), rough=0.30, metal=0.9, bump=0.05)
dye('iron', (0.120, 0.120, 0.130), vein=(0.08, 0.08, 0.09), edge=(0.42, 0.42, 0.44), dirt=(0.03, 0.03, 0.03), rough=0.42, metal=0.7, bump=0.15)
dye('teal', (0.025, 0.270, 0.250), vein=(0.014, 0.190, 0.180), edge=(0.30, 0.56, 0.54), dirt=(0.006, 0.050, 0.050), rough=0.32, wear=0.6, bump=0.03)
dye('orange', (0.780, 0.230, 0.030), vein=(0.62, 0.16, 0.02), edge=(0.95, 0.52, 0.22), dirt=(0.18, 0.05, 0.01), rough=0.32, wear=0.5, bump=0.03)
dye('felt', (0.045, 0.150, 0.060), vein=(0.030, 0.105, 0.042), edge=(0.14, 0.28, 0.14), rough=0.95, kind='cloth', scale=3.0, bump=0.3)
dye('satin', (0.050, 0.110, 0.360), vein=(0.03, 0.075, 0.26), edge=(0.22, 0.32, 0.62), rough=0.55, kind='cloth', scale=2.5, bump=0.2)
dye('paper', (0.780, 0.700, 0.540), vein=(0.68, 0.58, 0.40), edge=(0.92, 0.87, 0.76), dirt=(0.32, 0.25, 0.14), rough=0.85, bump=0.10, scale=2.0)
dye('card', (0.420, 0.270, 0.140), vein=(0.33, 0.20, 0.10), edge=(0.66, 0.50, 0.32), dirt=(0.12, 0.07, 0.03), rough=0.9, bump=0.2, scale=2.0)
dye('ink', (0.030, 0.026, 0.036), edge=(0.10, 0.09, 0.11), rough=0.75, bump=0.02)
dye('inkRed', (0.500, 0.030, 0.024), edge=(0.66, 0.16, 0.12), rough=0.75, bump=0.02)
dye('dark', (0.012, 0.009, 0.008), edge=(0.03, 0.02, 0.02), rough=1.0, bump=0.0)
dye('glowing', (1.0, 0.560, 0.180), kind='glow', glow=1.0, rough=0.6, clear=True)
dye('cheese', (0.860, 0.520, 0.100), vein=(0.74, 0.38, 0.05), edge=(0.98, 0.78, 0.36), dirt=(0.36, 0.16, 0.02), rough=0.48, bump=0.10, scale=2.0)
dye('hole', (0.480, 0.230, 0.030), edge=(0.80, 0.52, 0.16), dirt=(0.16, 0.06, 0.006), rough=0.6, bump=0.1)
dye('wax', (0.560, 0.040, 0.026), vein=(0.44, 0.024, 0.018), edge=(0.86, 0.34, 0.24), dirt=(0.12, 0.010, 0.008), rough=0.28, bump=0.05)
dye('rind', (0.700, 0.380, 0.110), vein=(0.56, 0.27, 0.06), edge=(0.88, 0.62, 0.30), dirt=(0.24, 0.10, 0.02), rough=0.7, bump=0.35, scale=2.0)
dye('thread', (0.720, 0.620, 0.440), vein=(0.46, 0.38, 0.24), edge=(0.90, 0.84, 0.68), rough=0.9, kind='cloth', scale=4.0, bump=0.2)
dye('straw', (0.620, 0.420, 0.160), vein=(0.38, 0.24, 0.08), edge=(0.84, 0.66, 0.36), dirt=(0.14, 0.08, 0.02), rough=0.9, bump=0.6, scale=3.0)
dye('plum', (0.250, 0.030, 0.120), vein=(0.16, 0.016, 0.075), edge=(0.50, 0.16, 0.32), dirt=(0.05, 0.006, 0.024), rough=0.88, kind='cloth', scale=3.0, bump=0.2)
dye('wool', (0.780, 0.730, 0.640), vein=(0.62, 0.56, 0.47), edge=(0.92, 0.89, 0.82), rough=0.95, bump=0.9, scale=3.0)
dye('pink', (0.780, 0.330, 0.360), vein=(0.66, 0.24, 0.28), edge=(0.92, 0.60, 0.60), dirt=(0.26, 0.09, 0.10), rough=0.8, kind='cloth', scale=3.0, bump=0.2)
dye('mint', (0.330, 0.600, 0.480), vein=(0.24, 0.48, 0.37), edge=(0.62, 0.80, 0.70), dirt=(0.09, 0.18, 0.14), rough=0.8, kind='cloth', scale=3.0, bump=0.2)


class Built(Parts):
    """Parts that know which of them are one piece. Alone, each is a piece of its own."""

    def __init__(self, seed=1):
        super().__init__(seed)
        self.pieces, self.held, self.under = [], None, None

    def add(self, bm, material, bone='root', **more):
        have = len(self.objects)
        smooth = more.pop('smooth', 40)
        super().add(bm, material, bone, smooth, **more)
        new = self.objects[have:]
        if self.under is not None:
            for obj in new:
                obj.data.transform(self.under)
        if self.held is None:
            self.pieces.extend([obj] for obj in new)
        else:
            self.held.extend(new)
        return self

    @contextlib.contextmanager
    def one(self):
        """All that is added is one piece."""
        if self.held is not None:
            yield self
            return
        self.held = []
        yield self
        self.pieces.append(self.held)
        self.held = None

    @contextlib.contextmanager
    def at(self, *where, **how):
        """All that is added stands somewhere else, or is turned: like kit.place."""
        was, own = self.under, place(*where, **how)
        self.under = own if was is None else was @ own
        yield self
        self.under = was

    def marked(self, name, wide=3.0):
        """All as one mesh, whose corners' colours say where the middle of their piece is, and a number of its own."""
        for i, piece in enumerate(self.pieces):
            low, high = Vector((9, 9, 9)), Vector((-9, -9, -9))
            for obj in piece:
                for v in obj.data.vertices:
                    low, high = Vector(map(min, low, v.co)), Vector(map(max, high, v.co))
            c = (low + high) / 2
            own = (i * 0.618034 + 0.13) % 1.0
            for obj in piece:
                layer = obj.data.color_attributes.new('Place', 'FLOAT_COLOR', 'POINT')
                layer.data.foreach_set('color', [0.5 + c.x / wide, c.z / wide, 0.5 + c.y / wide, own] * len(obj.data.vertices))
        return self.joined(name)


# ---- shapes

def block(p, at, size, stuff, turn=(0, 0, 0), bevel=0.014, **more):
    """A block by its foot's middle."""
    p.add(put(box(*size), at, turn), stuff, bevel=bevel, smooth=30, **more)


def disc(p, at, r, high, stuff, turn=(0, 0, 0), n=20, round_=0.012, **more):
    b = min(round_, high * 0.4, r * 0.4)
    p.add(put(lathe([(r - b, 0), (r, b), (r, high - b), (r - b, high)], n), at, turn), stuff, smooth=50, **more)


def turned(p, at, profile, stuff, turn=(0, 0, 0), n=20, smooth=50, **more):
    p.add(put(lathe(profile, n), at, turn), stuff, smooth=smooth, **more)


def cup(profile, n=30, wave=None):
    """A turned sheet that is open where it begins and ends; it is seen from outside if its profile goes up."""
    return rings([oval(max(r, 1e-4), max(r, 1e-4), z, n, wave=wave) for r, z in profile], caps=False)


def rod(p, a, b, r, stuff, n=8, **more):
    p.add(tube([a, b], [r, r], n), stuff, smooth=60, **more)


def match(p, a, b, thick=0.036, lit=False):
    """A match from a to b, its head at b."""
    a, b = Vector(a), Vector(b)
    long = (b - a).length
    with p.one():
        p.add(box(thick, thick, long), 'match', at=toward(a, b), bevel=0.003, smooth=30)
        p.add(put(ball(thick * 0.80, thick * 0.80, thick * 1.35, 10, 7), (0, 0, long - thick * 0.6)), 'burnt' if lit else 'sulphur', at=toward(a, b), smooth=80)


def arch(wide, high, deep, r, spring, n=10):
    """An upright block with a round gate through it, standing on z = 0."""
    way = [Vector((-r * math.cos(math.pi * i / n), 0, spring + r * math.sin(math.pi * i / n))) for i in range(n + 1)]
    inside = [(-r, 0)] + [(v.x, v.z) for v in way] + [(r, 0)]
    outline = [(-wide / 2, 0)] + inside + [(wide / 2, 0), (wide / 2, high), (-wide / 2, high)]
    bm = bmesh.new()
    front = [bm.verts.new((x, -deep / 2, z)) for x, z in outline]
    back = [bm.verts.new((x, deep / 2, z)) for x, z in outline]
    count = len(outline)
    for i in range(count):
        j = (i + 1) % count
        bm.faces.new((front[i], back[i], back[j], front[j]))
    # the faces as strips, or their corners would be joined across the opening
    top_l, top_r = count - 1, count - 2
    for side in (front, back):
        half = len(inside) // 2
        for i in range(1, half):
            bm.faces.new((side[i], side[i + 1], side[top_l]))
        bm.faces.new((side[0], side[1], side[top_l]))
        bm.faces.new((side[half], side[half + 1], side[top_r], side[top_l])) if len(inside) % 2 == 0 else bm.faces.new((side[half], side[top_r], side[top_l]))
        first = half + 1 if len(inside) % 2 == 0 else half
        for i in range(first, len(inside)):
            bm.faces.new((side[i], side[i + 1], side[top_r]))
        bm.faces.new((side[len(inside)], side[len(inside) + 1], side[top_r]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return bm


def letters(text, size, deep=0.012, round_=0.0, font=None):
    """Raised letters standing in x and z, their face to -y, about the origin. round_: bent round an upright column so thick."""
    curve = bpy.data.curves.new('letters', 'FONT')
    curve.body, curve.size, curve.extrude, curve.align_x, curve.align_y = text, size, deep / 2, 'CENTER', 'CENTER'
    curve.resolution_u = 3
    if font:
        curve.font = font
    obj = bpy.data.objects.new('letters', curve)
    bpy.context.scene.collection.objects.link(obj)
    mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bm = bmesh.new()
    bm.from_mesh(mesh)
    bpy.data.objects.remove(obj)
    bpy.data.meshes.remove(mesh)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
    bmesh.ops.transform(bm, matrix=Matrix.Rotation(math.radians(90), 4, 'X'), verts=bm.verts)
    if round_:
        long = max(e.calc_length() for e in bm.edges)
        bmesh.ops.triangulate(bm, faces=bm.faces)
        for v in bm.verts:
            a, r = v.co.x / round_, round_ - v.co.y
            v.co.x, v.co.y = r * math.sin(a), -r * math.cos(a)
    return bm


def flag(p, at, high, stuff, wide=0.22, tall=0.13, pole='beech', bend=0.02, sign=1):
    """A little cloth flag on its stick."""
    x, y, z = at
    with p.one():
        rod(p, at, (x, y, z + high), 0.011, pole, 7)
        p.add(put(ball(0.018, n=10, m=7), (x, y, z + high)), 'gold', smooth=80)
        us, vs = spread(0, 1, 7), (0.0, 0.5, 1.0)
        rows = [[Vector((x + sign * (0.012 + wide * u), y + bend * math.sin(5.2 * u) * u ** 0.5, z + high - 0.02 - tall * v + 0.02 * u * (0.5 - v))) for u in us] for v in vs]
        thick = 0.006
        loops = [[r[i] + Vector((0, d, 0)) for r in rows for d in (0,)] + [r[i] + Vector((0, thick, 0)) for r in reversed(rows)] for i in range(len(us))]
        p.add(rings(loops), stuff, smooth=60)
