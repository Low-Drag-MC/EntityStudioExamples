"""What people and years have put on the giant: moss to climb by, a holy rope, a gate, a lantern, a cherry tree, ivy and grass."""
import math

import numpy as np

from stone import axis_turn, noise

# the cells of the picture of leaves, four by four, counted from the lower left
GRASS, FERN, IVY, BEARD, FLOWERS, REED, TWIG, FROND = range(8)
LAYERS = 9


class Growth:
    def __init__(self, skin, seed=5):
        self.skin, self.rng = skin, np.random.default_rng(seed)

    # ---- plain things

    def slab(self, material, bone, at, half, turn=(0, 0, 0), bevel=0.04, tint=None, scale=1.0, open_=0.9):
        """A block with its edges taken off; turn is the shape's, in degrees."""
        at, half, r = np.asarray(at, float), np.asarray(half, float), min(bevel, min(half) * 0.9)
        points, faces, normals = [], [], []
        for axis in range(3):
            u, v = (axis + 1) % 3, (axis + 2) % 3
            for s in (1, -1):
                k = len(points)
                for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
                    p = np.zeros(3)
                    p[axis], p[u], p[v] = s * half[axis], a * (half[u] - r), b * (half[v] - r)
                    points.append(p)
                    n = np.zeros(3)
                    n[axis], n[u], n[v] = s, a * 0.35, b * 0.35
                    normals.append(n)
                faces += [(k, k + 1, k + 2), (k, k + 2, k + 3)] if s > 0 else [(k, k + 2, k + 1), (k, k + 3, k + 2)]
        # the edges between the six, then the corners
        points, normals = np.array(points), np.array(normals)
        faces += self.seams(points, half, r)
        rows = axis_turn(*turn)
        p = points @ rows.T + at
        n = normals @ rows.T
        which, f, uv = self.skin.boxed(points, np.array(faces), shift=np.tile(self.rng.uniform(0, 4, 3), (len(points), 1)))
        tint = self.rng.uniform() if tint is None else tint
        colours = np.tile([open_, tint, 0.0, 1.0], (len(which), 1))
        self.skin.add(material, bone, p[which], f, n[which], uv * scale, colours)

    @staticmethod
    def seams(points, half, r):
        """The faces along a slab's edges and at its corners."""
        out = []
        index = {}
        for i, p in enumerate(points):
            axis = i // 8
            index[(axis, *(int(np.sign(x)) for x in p))] = i
        for axis in range(3):
            a, b = (axis + 1) % 3, (axis + 2) % 3
            for sa in (1, -1):
                for sb in (1, -1):
                    low, high = [0, 0, 0], [0, 0, 0]
                    low[axis], high[axis] = -1, 1
                    for e in (low, high):
                        e[a], e[b] = sa, sb
                    quad = [index[(a, *low)], index[(a, *high)], index[(b, *high)], index[(b, *low)]]
                    out += Growth.facing(points, [(quad[0], quad[1], quad[2]), (quad[0], quad[2], quad[3])])
        for sx in (1, -1):
            for sy in (1, -1):
                for sz in (1, -1):
                    out += Growth.facing(points, [tuple(index[(axis, sx, sy, sz)] for axis in range(3))])
        return out

    @staticmethod
    def facing(points, faces):
        """Turned so that they look away from the middle."""
        out = []
        for f in faces:
            a, b, c = points[list(f)]
            out.append(f if np.dot(np.cross(b - a, c - a), a + b + c) > 0 else f[::-1])
        return out

    def tube(self, material, bone, path, radius, sides=8, tint=0.5, around=1.0, along=0.25, open_=0.9, caps=True):
        """Round a path, as thick at each of its places as radius tells."""
        path = np.asarray(path, float)
        k = len(path)
        radius = np.broadcast_to(np.asarray(radius, float), k)
        way = np.gradient(path, axis=0)
        way /= np.maximum(np.linalg.norm(way, axis=1, keepdims=True), 1e-9)
        side = np.cross(way[0], [0, 1, 0] if abs(way[0][1]) < 0.9 else [1, 0, 0])
        points, normals, uv = [], [], []
        gone = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(path, axis=0), axis=1))])
        angles = np.linspace(0, 2 * math.pi, sides + 1)
        for i in range(k):
            side = side - way[i] * side.dot(way[i])
            side /= np.linalg.norm(side)
            other = np.cross(way[i], side)
            out = np.cos(angles)[:, None] * side + np.sin(angles)[:, None] * other
            points.append(path[i] + out * radius[i])
            normals.append(out)
            uv.append(np.stack([angles / (2 * math.pi) * around, np.full(sides + 1, gone[i] * along)], 1))
        row = sides + 1
        faces = []
        for i in range(k - 1):
            a = np.arange(sides) + i * row
            faces += [np.stack([a, a + row, a + 1], 1), np.stack([a + 1, a + row, a + row + 1], 1)]
        points, normals, uv = (np.concatenate(x) for x in (points, normals, uv))
        faces = np.concatenate(faces)
        a, b, c = points[faces[0]]
        if np.dot(np.cross(b - a, c - a), normals[faces[0, 0]]) < 0:
            faces = faces[:, ::-1]
        if caps:
            extra = []
            for i, s in ((0, -1), (k - 1, 1)):
                m = len(points)
                points = np.concatenate([points, [path[i] + s * way[i] * radius[i] * 0.4], points[i * row:(i + 1) * row]])
                normals = np.concatenate([normals, [s * way[i]], normals[i * row:(i + 1) * row] * 0.6 + s * way[i] * 0.8])
                uv = np.concatenate([uv, uv[i * row:i * row + 1], uv[i * row:(i + 1) * row]])
                a = np.arange(sides) + m + 1
                f = np.stack([np.full(sides, m), a, a + 1], 1)
                p = points[f[0]]
                extra.append(f if np.dot(np.cross(p[1] - p[0], p[2] - p[0]), s * way[i]) > 0 else f[:, ::-1])
            faces = np.concatenate([faces] + extra)
        colours = np.tile([open_, tint, 0.0, 1.0], (len(points), 1))
        self.skin.add(material, bone, points, faces, normals, uv, colours)

    def card(self, bone, foot, up, right, high, wide, cell, normal, bend=0.0, sway=1.0, material='leaf', open_=0.85, rows=2):
        """A picture that stands on foot; seen from both sides. bend leans its end over, along normal."""
        foot, up, right, normal = (np.asarray(x, float) for x in (foot, up, right, normal))
        points, uv, colours, normals = [], [], [], []
        tint = self.rng.uniform()
        x0, y0 = cell % 4 / 4, cell // 4 / 4
        for i in range(rows + 1):
            t = i / rows
            middle = foot + up * high * t + normal * bend * t * t
            for s in (-1, 1):
                points.append(middle + right * s * wide / 2)
                uv.append([x0 + (0.5 + s * 0.485) / 4, y0 + (0.012 + 0.976 * t) / 4])
                colours.append([open_ * (0.55 + 0.45 * t), tint, sway * t, 1.0])
                normals.append(normal * 0.5 + up * 0.5 + np.array([0, 0.6, 0]))
        faces = []
        for i in range(rows):
            a = 2 * i
            faces += [(a, a + 1, a + 3), (a, a + 3, a + 2)]
        self.skin.add(material, bone, points, faces, normals, uv, colours)

    # ---- moss that one climbs by

    def pad(self, piece, side, s):
        """Layer over layer, each with fewer and higher blades: the material cuts them out by the blue."""
        at, half = np.array(piece['at'], float) * [s, 1, 1], np.array(piece['half'], float)
        thin = int(half.argmin())
        out = np.zeros(3)
        out[thin] = 1.0 if thin == 1 else np.sign(at[thin])
        u, v = np.zeros(3), np.zeros(3)
        a, b = [i for i in range(3) if i != thin]
        u[a], v[b] = 1, 1
        hu, hv, deep = half[a] + 0.1, half[b] + 0.1, half[thin]
        nu, nv = max(4, int(hu / 0.13)), max(4, int(hv / 0.13))
        g = np.stack(np.meshgrid(np.linspace(-1, 1, nu + 1), np.linspace(-1, 1, nv + 1), indexing='ij'), -1).reshape(-1, 2)
        # a square with its corners drawn in, and a ragged edge
        round_ = g * np.sqrt(1 - 0.32 * g[:, ::-1] ** 2)
        flat = round_ * [hu, hv]
        world = at + flat[:, :1] * u + flat[:, 1:] * v
        ragged = 1 + 0.10 * noise(world, 0.5, 31) + 0.06 * noise(world, 0.2, 32)
        world = at + flat[:, :1] * ragged[:, None] * u + flat[:, 1:] * ragged[:, None] * v
        rim = np.clip((1 - np.abs(g).max(1)) / 0.28, 0, 1)
        lump = 0.05 * noise(world, 0.55, 33)
        ground = deep - 0.17 - 0.24 * (1 - rim) ** 2 + lump * rim
        base = world + out * ground[:, None]
        row = nv + 1
        i = (np.arange(nu)[:, None] * row + np.arange(nv)[None]).ravel()
        faces = np.concatenate([np.stack([i, i + row, i + 1], 1), np.stack([i + 1, i + row, i + row + 1], 1)])
        p = base[faces[0]]
        if np.dot(np.cross(p[1] - p[0], p[2] - p[0]), out) < 0:
            faces = faces[:, ::-1]
        normals = out + (u * g[:, :1] + v * g[:, 1:]) * (1 - rim)[:, None] * 0.9
        uv = flat + self.rng.uniform(0, 1, 2)
        tint = 0.5 + 0.5 * noise(world, 0.8, 34)
        for layer in range(LAYERS):
            t = layer / (LAYERS - 1)
            # blades hang a little: moss on a wall grows downwards
            shift = np.array([0, -0.10 * t * t, 0]) if thin != 1 else np.zeros(3)
            points = base + out * (0.24 * t * (0.35 + 0.65 * rim))[:, None] + shift
            high = np.clip(t + (1 - rim) * 0.55 * (t > 0), 0, 1)
            colours = np.stack([0.45 + 0.55 * t * np.ones(len(points)), tint, high, np.ones(len(points))], 1)
            self.skin.add('moss', piece['bone'] + side, points, faces, normals, uv, colours)
        # what hangs over its lower edge
        if thin != 1:
            for x in np.linspace(-0.85, 0.85, int(hu * 4)):
                foot = at + u * x * hu - v * hv * 0.86 + out * (deep - 0.08)
                self.card(piece['bone'] + side, foot, (0, -1, 0), u * self.rng.choice([-1, 1]), self.rng.uniform(0.4, 0.75), 0.6, GRASS, out, bend=0.06)

    # ---- the rope

    def rope(self, bone, path, thick, strands=2, twist=1.1, tint=0.5):
        """Wound of strands, round a closed path or an open one."""
        path = np.asarray(path, float)
        gone = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(path, axis=0), axis=1))])
        at = np.linspace(0, gone[-1], int(gone[-1] / (thick * 0.62)))
        fine = np.stack([np.interp(at, gone, path[:, i]) for i in range(3)], 1)
        way = np.gradient(fine, axis=0)
        way /= np.linalg.norm(way, axis=1, keepdims=True)
        up = np.tile([0.0, 1.0, 0.0], (len(fine), 1))
        if abs(way[0][1]) > 0.8:
            up[:] = [1, 0, 0]
        side = np.cross(way, up)
        side /= np.linalg.norm(side, axis=1, keepdims=True)
        up = np.cross(side, way)
        for i in range(strands):
            a = at / thick * twist + 2 * math.pi * i / strands
            line = fine + (np.cos(a)[:, None] * side + np.sin(a)[:, None] * up) * thick * 0.5
            self.tube('rope', bone, line, thick * 0.56, sides=9 if thick > 0.3 else 6, tint=tint, around=2, along=0.6)

    def streamer(self, bone, at, out, size=1.0):
        """Folded paper that hangs from a holy rope, in four steps."""
        out = np.asarray(out, float)
        right = np.cross([0, 1, 0], out)
        p = np.asarray(at, float)
        wide, high = 0.34 * size, 0.42 * size
        for i in range(4):
            shift = right * (0.17 * size * (i % 2 * 2 - 1)) + out * 0.03 * i
            top = p + shift - np.array([0, high * i * 0.92, 0])
            points = [top + right * wide / 2, top - right * wide / 2, top - right * wide / 2 - [0, high, 0] + out * 0.05,
                      top + right * wide / 2 - [0, high, 0] + out * 0.05]
            n = out + np.array([0, 0.3 if i % 2 else -0.1, 0])
            sway = i / 4
            colours = [[0.95 - 0.12 * (i % 2), 0.5, sway, 1]] * 2 + [[0.95 - 0.12 * (i % 2), 0.5, sway + 0.25, 1]] * 2
            self.skin.add('paper', bone, points, Growth.away(points, [(0, 1, 2), (0, 2, 3)], out), [n] * 4, [[0, 1], [1, 1], [1, 0], [0, 0]], colours)

    @staticmethod
    def away(points, faces, out):
        a, b, c = (np.asarray(points[i]) for i in faces[0])
        return faces if np.dot(np.cross(b - a, c - a), out) > 0 else [f[::-1] for f in faces]

    # ---- the tree

    def limb(self, start, way, length, thick, bends, seed):
        """A crooked branch: its places and how thick it is there."""
        rng = np.random.default_rng(seed)
        way = np.asarray(way, float) / np.linalg.norm(way)
        path = [np.asarray(start, float)]
        k = 9
        turn = rng.normal(0, bends, (k, 3))
        for i in range(k):
            way = way + turn[i] + np.array([0, 0.06, 0])
            way /= np.linalg.norm(way)
            path.append(path[-1] + way * length / k)
        return np.array(path), thick * (1 - 0.72 * np.linspace(0, 1, k + 1) ** 0.8)

    def tree(self, bone, foot, size=1.0, seed=0, full=1.0, floor=None):
        """Crooked, with flat cushions of twigs; full is how many of these there are. Its roots go along the floor."""
        foot = np.asarray(foot, float)
        round_ = seed * 2.399
        trunk, thick = self.limb(foot, (0.25 * math.cos(round_), 1.0, 0.25 * math.sin(round_) + 0.12), 3.1 * size, 0.42 * size, 0.24, 8 + seed * 100)
        self.tube('wood', bone, trunk, thick, sides=11, tint=0.35, around=1, along=0.25)
        for i in range(6):
            a = i * 1.05 + 0.3 + round_
            way = np.array([math.cos(a), -0.55, math.sin(a)])
            root, t = self.limb(foot + np.array([0, 0.25, 0]), way, 0.8 * size, 0.17 * size, 0.12, 40 + i + seed * 100)
            if floor is not None:
                gone = np.linspace(0, 1, len(root))
                root[:, 1] = floor(root[:, 0], root[:, 2]) + 0.10 * size * (1 - gone) ** 1.5 - 0.20 * size * gone ** 1.5
            self.tube('wood', bone, root, t, sides=6, tint=0.3)
        ends = [(trunk[-1], 1.0)]
        for i, (at, a, high, length) in enumerate(((4, 0.4, 0.42, 2.3), (5, 2.5, 0.5, 2.1), (6, 4.4, 0.45, 2.3), (7, 1.4, 0.7, 1.6), (8, 5.4, 0.7, 1.5), (3, 3.5, 0.3, 1.9))):
            way = np.array([math.cos(a + round_), high, math.sin(a + round_)])
            path, t = self.limb(trunk[at], way, length * size, thick[at] * 0.6, 0.17, 70 + i + seed * 100)
            self.tube('wood', bone, path, t, sides=7, tint=0.35)
            ends += [(path[-1], 1.0), (path[6], 0.75)]
        for middle, big in ends:
            r = 0.98 * size * big
            for _ in range(int(52 * big * full)):
                n = self.rng.normal(size=3)
                n /= np.linalg.norm(n)
                p = middle + n * [r, r * 0.62, r] * self.rng.uniform(0.55, 1.0) + np.array([0, 0.18, 0])
                up = self.rng.normal(size=3) + [0, 0.5, 0]
                up /= np.linalg.norm(up)
                right = np.cross(up, n)
                right /= np.linalg.norm(right)
                wide = self.rng.uniform(0.55, 0.85) * size
                shade = 0.55 + 0.45 * np.clip(0.5 + 0.6 * n[1], 0, 1)
                self.puff(bone, p, up, right, wide, n, shade)
        return trunk

    def bush(self, bone, foot, size=1.0, twigs=38):
        """Low and round, of the same twigs as the trees."""
        foot = np.asarray(foot, float)
        for _ in range(twigs):
            n = self.rng.normal(size=3)
            n[1] = abs(n[1]) * 0.9 + 0.05
            n /= np.linalg.norm(n)
            p = foot + n * [size, size * 0.72, size] * self.rng.uniform(0.6, 1.0)
            up = self.rng.normal(size=3) + [0, 0.6, 0]
            up /= np.linalg.norm(up)
            right = np.cross(up, n)
            right /= np.linalg.norm(right)
            self.puff(bone, p, up, right, self.rng.uniform(0.55, 0.85) * size ** 0.5, n, 0.42 + 0.58 * np.clip(n[1] * 1.3, 0, 1), 0.3)

    def puff(self, bone, middle, up, right, wide, out, shade, sway=0.6):
        """A twig full of leaves or blossom."""
        tint, cell = self.rng.uniform(), self.rng.integers(0, 4)
        x0, y0 = cell % 2 / 2, cell // 2 / 2
        points, uv, colours = [], [], []
        for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
            points.append(middle + (right * a + up * b) * wide / 2)
            uv.append([x0 + (0.5 + a * 0.485) / 2, y0 + (0.5 + b * 0.485) / 2])
            colours.append([shade, tint, sway, 1.0])
        n = out * 0.75 + np.array([0, 0.45, 0])
        self.skin.add('bloom', bone, points, [(0, 1, 2), (0, 2, 3)], [n] * 4, uv, colours)

    # ---- the gate and the lantern

    def gate(self, bone, foot, wide=1.75, high=3.3, thick=1.0):
        """A holy gate, red once."""
        x, y, z = foot
        t = thick
        for s in (1, -1):
            self.tube('red', bone, [(x + s * wide * 1.04, y - 0.25, z), (x + s * wide, y + high * 0.5, z), (x + s * wide * 0.95, y + high, z)], [0.19 * t, 0.17 * t, 0.15 * t], sides=12, tint=0.6, along=0.3)
            self.slab('stone', bone, (x + s * wide * 1.04, y + 0.02, z), (0.3 * t, 0.16 * t, 0.3 * t), bevel=0.06, tint=0.4)
        self.slab('red', bone, (x, y + high * 0.76, z), (wide * 1.22, 0.11 * t, 0.1 * t), bevel=0.03, tint=0.5)
        self.slab('red', bone, (x, y + high * 0.88, z), (0.1 * t, 0.2 * t, 0.07 * t), bevel=0.02, tint=0.4)
        k = 8
        for i in range(k):
            a, b = -1 + 2 * i / k, -1 + 2 * (i + 1) / k
            m = (a + b) / 2
            rise = 0.22 * t * abs(m) ** 2.2
            turn = math.degrees(math.atan2(0.22 * t * (abs(b) ** 2.2 - abs(a) ** 2.2), wide * 1.42 * 2 / k))
            at = (x + m * wide * 1.42, y + high + rise, z)
            self.slab('red', bone, at, (wide * 1.42 / k + 0.03, 0.10 * t, 0.14 * t), (0, 0, turn), bevel=0.02, tint=0.55)
            self.slab('wood', bone, (at[0], at[1] + 0.16 * t, z), (wide * 1.46 / k + 0.03, 0.07 * t, 0.2 * t), (0, 0, turn), bevel=0.02, tint=0.15)
        sag = [(x + s * wide * 0.93, y + high * 0.70 - 0.32 * t * (1 - s * s), z + 0.02) for s in np.linspace(-1, 1, 15)]
        self.rope(bone, sag, 0.10 * t)
        for s in (-0.5, 0.0, 0.5):
            self.streamer(bone, (x + s * wide, y + high * 0.70 - 0.32 * t * (1 - s * s) - 0.05, z + 0.1 * t), (0, 0, 1), 0.55 * t)

    def lantern(self, bone, foot, size=1.0):
        """Of stone, with a fire house; the flame is 1.24 of its sizes up."""
        def up(x, y, z):
            return foot[0] + x * size, foot[1] + y * size, foot[2] + z * size
        self.slab('stone', bone, up(0, 0.08, 0), np.array((0.42, 0.14, 0.42)) * size, bevel=0.06, tint=0.7)
        self.tube('stone', bone, [up(0, 0.2, 0), up(0, 0.55, 0), up(0, 0.92, 0)], [0.2 * size, 0.155 * size, 0.2 * size], sides=8, tint=0.6, along=0.25)
        self.slab('stone', bone, up(0, 0.99, 0), np.array((0.36, 0.08, 0.36)) * size, bevel=0.04, tint=0.8)
        for sx in (1, -1):
            for sz in (1, -1):
                self.slab('stone', bone, up(sx * 0.23, 1.24, sz * 0.23), np.array((0.05, 0.19, 0.05)) * size, bevel=0.02, tint=0.7)
        before = len(self.skin.c)
        self.slab('glow', bone, up(0, 1.24, 0), np.array((0.2, 0.18, 0.2)) * size, bevel=0.03)
        self.skin.c[before] = np.tile([7 / 8, 1.0, 1.0, 1.0], (len(self.skin.c[before]), 1))
        for i, (r, h) in enumerate(((0.52, 0.06), (0.40, 0.07), (0.26, 0.07), (0.12, 0.08))):
            self.slab('stone', bone, up(0, 1.48 + i * 0.10, 0), np.array((r, h, r)) * size, bevel=0.05, tint=0.5)

    # ---- what grows by itself

    def scatter(self, bones, count, choose, plant):
        """plant(place, way out) at some of the stone's points on those bones."""
        spots, outs = [], []
        for v, n, b, c, m in zip(self.skin.v, self.skin.n, self.skin.b, self.skin.c, self.skin.m):
            if m[0] != self.skin.materials['stone']:
                continue
            mine = np.isin(b, [self.skin.bones[x] for x in bones]) & choose(v, n, c)
            spots.append(v[mine])
            outs.append(n[mine])
        spots, outs = np.concatenate(spots), np.concatenate(outs)
        for i in self.rng.choice(len(spots), min(count, len(spots)), replace=False):
            plant(spots[i], outs[i])

    def tuft(self, bone, cell=GRASS, high=(0.3, 0.55)):
        def plant(p, n):
            a = self.rng.uniform(0, math.pi)
            h = self.rng.uniform(*high)
            for k in range(3):
                right = np.array([math.cos(a + k * 1.05), 0, math.sin(a + k * 1.05)])
                self.card(bone, p - np.array([0, 0.05, 0]), (0, 1, 0), right, h, h * 1.15, cell, np.cross(right, [0, 1, 0]), bend=self.rng.uniform(-0.1, 0.1))
        return plant

    def ivy(self, bone, high=(0.7, 1.4)):
        """Lies on the stone and hangs down along it."""
        def plant(p, n):
            down = np.array([0, -1.0, 0]) + n * n[1]
            down /= np.linalg.norm(down)
            right = np.cross(down, n)
            h = self.rng.uniform(*high)
            self.card(bone, p + n * 0.05, down, right, h, h * self.rng.uniform(0.5, 0.75), IVY, n, bend=0.03, sway=0.25, rows=3)
        return plant
