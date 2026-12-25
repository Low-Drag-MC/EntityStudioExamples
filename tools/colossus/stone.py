"""Shapes told as distances, and the stones they are laid of.

Everything here is in the table's axes (body.json): up +Y, front -Z, the giant's left at -X.
A distance is below nothing inside. Places are arrays of shape (n, 3).
"""
import numpy as np


# ---- chance that is the same every time

def hashed(cells, salt=0):
    """A number from 0 to 1 for every whole place."""
    c = cells.astype(np.int64)
    h = (c[..., 0] * 73856093) ^ (c[..., 1] * 19349663) ^ (c[..., 2] * 83492791) ^ (salt * 2654435761)
    h = (h ^ (h >> 13)) * 1274126177 & 0x7fffffff
    h = (h ^ (h >> 15)) * 1911520717 & 0x7fffffff
    return (h & 0xffffff) / float(0xffffff)


def noise(p, size, salt=0):
    """Smooth hills and hollows from -1 to 1, about size across."""
    q = p / size
    low = np.floor(q)
    f = q - low
    f = f * f * f * (f * (f * 6 - 15) + 10)
    out = 0
    for i in range(8):
        step = np.array([i & 1, i >> 1 & 1, i >> 2 & 1])
        w = np.prod(np.where(step, f, 1 - f), axis=-1)
        out = out + w * hashed(low + step, salt)
    return out * 2 - 1


def rough(p, size, octaves=3, salt=0):
    out, strength, whole = 0, 1.0, 0.0
    for i in range(octaves):
        out = out + strength * noise(p, size / 2 ** i, salt + i)
        whole += strength
        strength *= 0.5
    return out / whole


# ---- plain shapes

def box(p, at, half, round_=0.2, turn=None):
    q = p - np.asarray(at, float)
    if turn is not None:
        q = q @ np.asarray(turn, float)
    half = np.asarray(half, float)
    r = min(round_, half.min() * 0.98)
    d = np.abs(q) - (half - r)
    return np.linalg.norm(np.maximum(d, 0), axis=-1) + np.minimum(d.max(axis=-1), 0) - r


def egg(p, at, half):
    q = (p - np.asarray(at, float)) / np.asarray(half, float)
    k = np.linalg.norm(q, axis=-1)
    return (k - 1) * min(half) * (0.5 + 0.5 * np.clip(k, 0, 1))


def rod(p, a, b, ra, rb=None):
    """From a to b, thick ra there and rb here, with round ends."""
    a, b = np.asarray(a, float), np.asarray(b, float)
    rb = ra if rb is None else rb
    ab = b - a
    t = np.clip(((p - a) @ ab) / (ab @ ab), 0, 1)
    return np.linalg.norm(p - a - t[:, None] * ab, axis=-1) - (ra + (rb - ra) * t)


def either(a, b, k=0.0):
    """Both together, melted into each other over k."""
    if k <= 0:
        return np.minimum(a, b)
    h = np.maximum(k - np.abs(a - b), 0) / k
    return np.minimum(a, b) - h * h * k * 0.25


def both(a, b, k=0.0):
    return -either(-a, -b, k)


def without(a, b, k=0.0):
    return both(a, -b, k)


def axis_turn(x=0.0, y=0.0, z=0.0):
    """Degrees about each axis, as rows that take a place into the turned shape's own axes."""
    x, y, z = np.radians([x, y, z])
    rx = np.array([[1, 0, 0], [0, np.cos(x), -np.sin(x)], [0, np.sin(x), np.cos(x)]])
    ry = np.array([[np.cos(y), 0, np.sin(y)], [0, 1, 0], [-np.sin(y), 0, np.cos(y)]])
    rz = np.array([[np.cos(z), -np.sin(z), 0], [np.sin(z), np.cos(z), 0], [0, 0, 1]])
    return rz @ ry @ rx


# ---- a body laid of stones

class Rock:
    """form(p) is the shape; it is laid of stones about size (x, y, z) big, with dark gaps between."""

    def __init__(self, form, low, high, size, seed, gap=0.05, uneven=0.06, tilt=0.04, grain=0.035, core=0.32, flat=0.10,
                 edge=0.10, extra=(), cut=None):
        self.form, self.low, self.high = form, np.asarray(low, float), np.asarray(high, float)
        self.size = np.broadcast_to(np.asarray(size, float), 3).copy()
        self.gap, self.grain, self.core, self.flat, self.edge, self.cut = gap, grain, core, flat, edge, cut
        self.seed = seed
        rng = np.random.default_rng(seed)
        self.seeds = self.scatter(rng, extra)
        n = len(self.seeds)
        self.out = rng.uniform(-1, 1, n) * uneven
        self.lean = rng.normal(0, tilt, (n, 3))
        self.tint = rng.uniform(0, 1, n)
        self.way = slope(form, self.seeds)
        self.deep = form(self.seeds)

    def scatter(self, rng, extra):
        """Places that keep apart, near the shape's skin: what is deep inside nobody sees."""
        tries = rng.uniform(self.low, self.high, (12000, 3))
        d = self.form(tries)
        deep = self.size.max() * 0.62
        tries = tries[(d < 0.02) & (d > -deep)]
        kept = [np.asarray(e, float) for e in extra]
        wide = [1.0] * len(kept)
        # great ones, and small ones between them
        for t, w in zip(tries, rng.choice([1.15, 0.95, 0.6], len(tries), p=[0.45, 0.35, 0.2])):
            if all(np.linalg.norm((t - k) / self.size) > 0.86 * (w + other) / 2 for k, other in zip(kept, wide)):
                kept.append(t)
                wide.append(w)
        # one alone still needs a neighbour, far off
        while len(kept) < 2:
            kept.append(self.high + 40 * self.size)
        return np.array(kept)

    def cells(self, p):
        """(which stone, how far to the gap beside it)"""
        q, s = p / self.size, self.seeds / self.size
        best = np.empty(len(p), int)
        seam = np.empty(len(p))
        for i in range(0, len(p), 60000):
            part = q[i:i + 60000]
            d = ((part[:, None, :] - s[None]) ** 2).sum(-1)
            order = np.argpartition(d, 1, axis=1)[:, :2]
            row = np.arange(len(part))
            a, b = order[:, 0], order[:, 1]
            swap = d[row, a] > d[row, b]
            a, b = np.where(swap, b, a), np.where(swap, a, b)
            way = (s[b] - s[a]) / self.size
            # how far it is to the plane between the two, in blocks
            seam[i:i + 60000] = (d[row, b] - d[row, a]) * 0.5 / np.maximum(np.linalg.norm(way, axis=1), 1e-6)
            best[i:i + 60000] = a
        return best, seam

    def far(self, p, whole=False):
        cell, seam = self.cells(p)
        warp = 0.05 * noise(p, 0.7, self.seed + 5)
        form = self.form(p)
        # each is hewn flat, more or less, on the side that shows
        plane = ((p - self.seeds[cell]) * self.way[cell]).sum(-1) + self.deep[cell]
        face = both(form, plane + self.flat, 0.08) if self.flat is not None else form
        face = face + self.out[cell] + ((p - self.seeds[cell]) * self.lean[cell]).sum(-1)
        face = face + self.grain * rough(p, 0.55, 3, self.seed) + 0.02 * np.abs(noise(p, 0.21, self.seed + 9))
        d = both(face, self.gap + warp * 0.5 - seam, self.edge)
        inner = form + self.core + 0.05 * noise(p, 0.5, self.seed + 3)
        if self.cut is not None:
            groove = self.cut(p)
            d, inner = both(d, -groove, 0.05), both(inner, -groove, 0.05)
        if whole:
            return np.minimum(d, inner), cell, seam, inner < d
        return np.minimum(d, inner)


def slope(far, p, h=0.025):
    """Which way out is, at p."""
    n = np.empty_like(p)
    for axis in range(3):
        step = np.zeros(3)
        step[axis] = h
        n[:, axis] = far(p + step) - far(p - step)
    return n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)


def shade(far, p, n, steps=(0.06, 0.16, 0.34, 0.6)):
    """How open the place is, 0 to 1."""
    hidden, weight = 0, 1.0
    for h in steps:
        hidden = hidden + weight * np.maximum(h - far(p + n * h), 0) / h
        weight *= 0.75
    return np.clip(1 - hidden * 0.62, 0, 1)


def mesh(far, low, high, step, adaptivity=0.0):
    """(points, triangles) of the skin of what far() tells."""
    import openvdb
    low, high = np.asarray(low, float) - 3 * step, np.asarray(high, float) + 3 * step
    count = np.ceil((high - low) / step).astype(int) + 1
    axes = [low[i] + step * np.arange(count[i]) for i in range(3)]
    grid = np.stack(np.meshgrid(*axes, indexing='ij'), -1).reshape(-1, 3)
    values = np.empty(len(grid), np.float32)
    for i in range(0, len(grid), 400000):
        values[i:i + 400000] = far(grid[i:i + 400000])
    field = openvdb.FloatGrid(1.0)
    field.copyFromArray(values.reshape(count))
    points, triangles, quads = field.convertToPolygons(0.0, adaptivity)
    faces = [triangles] if len(triangles) else []
    if len(quads):
        faces += [quads[:, [0, 1, 2]], quads[:, [0, 2, 3]]]
    return low + points * step, np.concatenate(faces).astype(int)
