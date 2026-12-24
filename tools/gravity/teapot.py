"""The teapot that flies: its spout is its gun, its lid is its temper, and it keeps itself up on steam."""
import math

from mathutils import Matrix, Vector

import kit
from kit import aim, ball, box, curved, euler, glazed, lathe, place, put, spun, tube
from vase import ring  # and the looks of china

# its middle is the origin, and the belly's middle too


class Pot:
    """Bones that are all turned and moved by hand: <bone>_r, <bone>_p."""

    def __init__(self):
        self.bones = {
            'root': ((0, 0, 0), (0, 0, 0.1), None),
            'belly': ((0, 0, 0), (0, 0, 0.2), 'root'),
            'lid': ((0, 0, 0.215), (0, 0, 0.36), 'belly'),
            'knob': ((0, 0, 0.30), (0, 0, 0.40), 'lid'),
            'spout': ((0, -0.24, -0.15), (0, -0.44, -0.02), 'belly'),
            'mouth': ((0, -0.44, -0.02), (0, -0.54, 0.0), 'spout'),
            'eye': ((0, -0.255, 0.115), (0, -0.33, 0.115), 'belly'),
            'handle': ((0, 0.22, 0.10), (0, 0.42, 0.10), 'belly'),
            'fin.L': ((0.24, 0.02, -0.04), (0.44, 0.02, -0.02), 'belly'),
            'fin.R': ((-0.24, 0.02, -0.04), (-0.44, 0.02, -0.02), 'belly'),
            'foot': ((0, 0, -0.22), (0, 0, -0.32), 'belly'),
        }

    def stance(self, **over):
        c = {}
        for bone in self.bones:
            c[bone + '_r'], c[bone + '_p'] = euler(0), Vector()
        for key, value in over.items():
            c[key] = euler(*value) if key.endswith('_r') else Vector(value)
        return c

    def pose(self, c):
        return {bone: (c[bone + '_r'], c[bone + '_p']) for bone in self.bones}


BODY = Pot()
SHAPES = {}
SIZE = 1.1
BROKEN = {'belly': (('belly',), 8), 'lid': (('lid', 'knob'), 2), 'spout': (('spout', 'mouth'), 1), 'eye': (('eye',), 1), 'handle': (('handle',), 1), 'foot': (('foot',), 1),
          'finL': (('fin.L',), 1), 'finR': (('fin.R',), 1)}

BELLY = curved([(0.128, 0.226), (0.150, 0.222), (0.158, 0.205), (0.230, 0.172), (0.292, 0.100), (0.312, 0.010), (0.292, -0.085), (0.235, -0.165), (0.165, -0.210), (0.150, -0.222)], 3)


def model(parts):
    parts.add(spun(BELLY, 44, turned=30), 'pot', 'belly')
    parts.add(ring(0.224, 0.146, 0.010, 0.008, 32), 'brass', 'belly')
    parts.add(lathe([(0.0, 0.10), (0.10, 0.12), (0.132, 0.226)], 24), 'soot', 'belly')
    parts.add(lathe([(0.0, -0.228), (0.110, -0.228), (0.150, -0.222)], 28), 'biscuit', 'belly')
    # what it stands on when it stands: a brass burner with a throat for the steam
    parts.add(lathe(curved([(0.150, -0.222), (0.176, -0.236), (0.172, -0.262), (0.128, -0.274), (0.104, -0.300), (0.128, -0.330), (0.116, -0.336), (0.086, -0.302), (0.070, -0.25)], 2), 28), 'brass', 'foot')
    parts.add(lathe([(0.0, -0.262), (0.088, -0.262), (0.094, -0.296)], 20), 'ember', 'foot')
    for i in range(8):
        a = 2 * math.pi * i / 8
        parts.add(put(ball(0.012, 0.012, 0.012, 8, 5), (0.174 * math.cos(a), 0.174 * math.sin(a), -0.249)), 'iron', 'foot')
    # the lid
    lid = curved([(0.0, 0.318), (0.052, 0.312), (0.104, 0.284), (0.140, 0.246), (0.154, 0.232), (0.156, 0.224)], 3)
    parts.add(spun(lid, 36, sheet=(0.12, 1.0)), 'dome', 'lid')
    parts.add(lathe([(0.0, 0.225), (0.122, 0.205), (0.124, 0.224), (0.156, 0.224)], 30), 'white', 'lid')
    parts.add(lathe(curved([(0.0, 0.385), (0.024, 0.380), (0.036, 0.358), (0.028, 0.336), (0.014, 0.324), (0.020, 0.310), (0.040, 0.306)], 2), 18), 'gold', 'knob')
    # the spout, a goose's neck, with a brass lip for a muzzle
    line = curved([(0.18, -0.165), (0.26, -0.160), (0.335, -0.125), (0.385, -0.070), (0.435, -0.022), (0.505, 0.000)], 3)
    path = [Vector((0, -y, z)) for y, z in line]
    radii = [0.094 - 0.054 * min(1.0, 1.18 * i / (len(path) - 1)) ** 0.75 for i in range(len(path))]
    parts.add(glazed(path, radii, 18, (0.98, 0.02)), 'pipe', lambda p: {'spout': 1 - kit.between(0.42, 0.46, -p.y), 'mouth': kit.between(0.42, 0.46, -p.y)})
    way = (path[-1] - path[-2]).normalized()
    turn = way.to_track_quat('Z', 'Y').to_matrix().to_4x4()
    at = Matrix.Translation(path[-1]) @ turn
    parts.add(kit.moved(lathe(curved([(0.030, -0.030), (0.046, -0.024), (0.044, -0.008), (0.040, 0.012), (0.054, 0.036), (0.046, 0.040), (0.026, 0.010)], 2), 20), at), 'brass', 'mouth')
    parts.add(kit.moved(lathe([(0.0, 0.002), (0.030, 0.004), (0.036, 0.022)], 16), at), 'soot', 'mouth')
    # one eye over it, under a lid of brass
    parts.add(put(lathe(curved([(0.072, 0.0), (0.082, 0.018), (0.070, 0.044), (0.056, 0.046), (0.052, 0.024), (0.0, 0.024)], 1), 26), (0, -0.236, 0.122), (76, 0, 0)), 'brass', 'eye')
    parts.add(put(ball(0.054, 0.054, 0.026, 20, 8), (0, -0.266, 0.130), (76, 0, 0)), 'eye', 'eye')
    parts.add(put(ball(0.021, 0.021, 0.012, 12, 6), (0, -0.289, 0.136), (76, 0, 0)), 'pupil', 'eye')
    brow = kit.shell(lambda u, v: (0.086 * math.cos(math.radians(u)), v, 0.086 * math.sin(math.radians(u))), kit.spread(18, 162, 10), kit.spread(-0.034, 0.034, 3), 0.010)
    parts.add(put(brow, (0, -0.268, 0.132), (-14, 0, 0)), 'brass', 'eye')
    # the handle, wound with cane as they are
    loop = [Vector((0, y, z)) for y, z in curved([(0.215, 0.135), (0.300, 0.185), (0.400, 0.150), (0.432, 0.050), (0.390, -0.060), (0.300, -0.110), (0.262, -0.105)], 3)]
    parts.add(glazed(loop, [0.026 if 0.25 < i / (len(loop) - 1) < 0.75 else 0.030 for i in range(len(loop))], 12, (0.0, 1.0)), 'pipe', 'handle')
    cane = loop[5:-6]
    twist = []
    for i in range(90):
        t = i / 89 * (len(cane) - 1)
        k = min(int(t), len(cane) - 2)
        p = cane[k].lerp(cane[k + 1], t - k)
        along = (cane[k + 1] - cane[k]).normalized()
        side = along.cross(Vector((1, 0, 0)))
        a = 2 * math.pi * i / 90 * 11
        twist.append(p + Vector((1, 0, 0)) * 0.029 * math.cos(a) + side * 0.029 * math.sin(a))
    parts.add(tube(twist, 0.0085, 5), 'cane', 'handle')
    for end in (loop[1], loop[-2]):
        parts.add(put(ball(0.038, 0.038, 0.038, 12, 7), end), 'brass', 'handle')
    # two spoons to steer with
    for s, side in ((1, '.L'), (-1, '.R')):
        parts.add(put(lathe(curved([(0.050, 0.0), (0.054, 0.012), (0.036, 0.030), (0.020, 0.036)], 1), 18), (s * 0.292, 0.02, -0.02), (0, s * 90, 0)), 'brass', 'belly')
        rows = []
        for x, half, thick, z in ((0.30, 0.016, 0.012, -0.02), (0.36, 0.020, 0.012, -0.012), (0.42, 0.034, 0.014, 0.0), (0.47, 0.058, 0.018, 0.006), (0.52, 0.068, 0.020, 0.004), (0.565, 0.056, 0.016, 0.0),
                                  (0.590, 0.026, 0.008, 0.0)):
            rows.append([(s * x, 0.02 + half * math.cos(a) * 1.15, z + thick * math.sin(a)) for a in (2 * math.pi * i / 14 for i in range(14))])
        spoon = kit.rings(rows)
        own = spoon.verts.layers.float_vector.new('Own')
        for v in spoon.verts:
            a = math.atan2(v.co.z, v.co.y - 0.02)
            v[own] = (math.cos(a), math.sin(a), 0.98 - 0.9 * (abs(v.co.x) - 0.30) / 0.30)
        parts.add(spoon, 'cup', 'fin' + side, smooth=70)
