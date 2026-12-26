"""A gown that hangs from the waist to the floor on a ring of bones, for the pieces that glide."""
import math

from mathutils import Vector

from kit import between, rings, shell, spread, tube

WAYS = {'F': -90, 'B': 90, 'L': 0, 'R': 180}


def bones(waist, knee, foot, r0, r1, r2):
    out = []
    for way, a in WAYS.items():
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        out.append((f'gown{way}1', (r0 * c, r0 * s, waist), (r1 * c, r1 * s, knee), 'hips'))
        out.append((f'gown{way}2', (r1 * c, r1 * s, knee), (r2 * c, r2 * s, foot), f'gown{way}1'))
    return out


def weights(waist, knee, foot):
    def of(p):
        a = math.degrees(math.atan2(p.y, p.x))
        share = {}
        for way, b in WAYS.items():
            d = abs((a - b + 180) % 360 - 180)
            share[way] = max(0.0, 1 - d / 90) if d < 90 else 0.0
        total = sum(share.values()) or 1.0
        low = 1 - between(knee - 0.12, knee + 0.12, p.z)
        hip = between(waist - 0.18, waist - 0.02, p.z)
        out = {'hips': hip}
        for way, w in share.items():
            w = w / total * (1 - hip)
            out[f'gown{way}1'] = w * (1 - low)
            out[f'gown{way}2'] = w * low
        return out
    return of


def gown(profile, folds, deep, squash=1.0, n=48, thick=0.0):
    """profile: (radius, height) from the hem up; folds run deeper towards the hem."""
    top, foot = profile[-1][1], profile[0][1]
    loops = []
    for r, z in profile:
        k = deep * (1 - between(foot, top, z)) ** 0.8
        loop = []
        for i in range(n):
            a = 2 * math.pi * i / n
            fold = math.cos(folds * a) + 0.35 * math.cos(2 * folds * a + 0.8)
            q = r * (1 + k * fold)
            loop.append(Vector((q * math.cos(a), squash * q * math.sin(a), z)))
        loops.append(loop)
    inner = [Vector((p.x * 0.94, p.y * 0.94, p.z + 0.01)) for p in loops[0]]
    high = [Vector((p.x * 0.80, p.y * 0.80, top - 0.05)) for p in loops[-1]]
    return rings([high, inner] + loops), loops[0]


def hem(loop, size):
    return tube([Vector((p.x * 1.01, p.y * 1.01, p.z + size * 0.6)) for p in loop + loop[:1]], size, 5)


def sheet(path, wide, us=9, thick=0.014, side=1.0):
    """A cloth down a path of (y, z, half width, sag): a cape, a veil, a train."""
    count = len(path)

    def surface(u, v):
        i = min(count - 2, int(v))
        t = v - i
        y, z, w, sag = (a + (b - a) * t for a, b in zip(path[i], path[i + 1]))
        fold = 0.012 * math.cos(u * math.pi * 5) * v
        return Vector((u * w, y + side * (sag * (1 - u * u)) * 1.0 + fold, z))
    return shell(surface, spread(-1, 1, us), [i * 0.5 for i in range(2 * count - 1)], -side * thick), \
        [surface(u, count - 1) for u in spread(-1, 1, us)]
