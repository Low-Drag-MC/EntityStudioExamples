"""The musketeer: blue coat, a cocked hat with a plume, a rolled blanket and a cork gun."""
import math

from mathutils import Vector

from kit import ball, lathe, petal, put, rings, shell, slab, spread, tube
from soldier import GRIP, TRUNK, buttons, trunk
from toys import arm, belt, epaulette, features, head, leg, strap, tails, tin_man

BODY = tin_man()
BODY.height = 2.02


def cocked(parts, z, felt='navy', rim='gold', bone='head'):
    """A round brim turned up on three sides."""
    n = 48

    def edge(a, r, lift):
        c = 0.5 + 0.5 * math.cos(3 * a)
        far = 0.200 + (0.360 - 0.200) * c ** 0.8 if r > 0.99 else 0.200 * r + (0.200 + (0.360 - 0.200) * c ** 0.8 - 0.200) * max(0.0, (r - 0.5) / 0.5) ** 1.3
        up = lift * (1 - c) ** 1.1 * max(0.0, (r - 0.45) / 0.55) ** 1.4 + 0.02 * c * r
        return Vector((far * math.sin(a), -far * math.cos(a), z + up))
    turns = [2 * math.pi * i / n for i in range(n)]
    loops = [[edge(a, r, 0.185) for a in turns] for r in (0.80, 0.90, 1.0)] + [[edge(a, r, 0.185) + Vector((0, 0, 0.018)) for a in turns] for r in (1.0, 0.90, 0.80)]
    parts.add(rings(loops, close=True), felt, bone, smooth=60)
    top = [edge(a, 1.0, 0.185) + Vector((0, 0, 0.010)) for a in turns]
    parts.add(tube(top + [top[0], top[1]], 0.013, 6), rim, bone, smooth=80)
    parts.add(put(lathe([(0.188, -0.03), (0.196, 0.04), (0.188, 0.12), (0.150, 0.185), (0.080, 0.215), (0.0005, 0.220)], 22), (0, 0, z)), felt, bone, smooth=80)


def corkgun(parts, grip, bone='item.R'):
    """A toy's musket along the fist's grip: its butt behind, a cork in its muzzle."""
    x, _, z = grip
    outline = [(-0.340, -0.115), (-0.345, 0.005), (-0.140, 0.030), (0.560, 0.030), (0.580, 0.000), (0.060, -0.022), (-0.060, -0.034), (-0.160, -0.070)]
    stock = [[(x + s * 0.028, -y, z + h) for y, h in outline] for s in (1, -1)]
    parts.add(rings(stock), 'stock', bone, bevel=0.012, smooth=40)
    parts.add(tube([(x, 0.12, z + 0.040), (x, -0.40, z + 0.040), (x, -0.800, z + 0.040)], [0.026, 0.023, 0.023], 10), 'steel', bone, smooth=80)
    parts.add(put(lathe([(0.026, 0), (0.036, 0.02), (0.044, 0.075), (0.040, 0.078)], 12), (x, -0.780, z + 0.040), (90, 0, 0)), 'gold', bone, smooth=60)
    parts.add(put(lathe([(0.034, 0), (0.030, 0.085), (0.026, 0.090), (0.0005, 0.091)], 12), (x, -0.835, z + 0.040), (90, 0, 0)), 'cork', bone, smooth=50)
    for y in (-0.20, -0.48):
        parts.add(put(lathe([(0.036, 0), (0.038, 0.006), (0.038, 0.026), (0.036, 0.032)], 12), (x, y, z + 0.030), (90, 0, 0)), 'gold', bone, smooth=50)
    parts.add(tube([(x, 0.03, z + 0.060), (x, 0.065, z + 0.110), (x, 0.040, z + 0.128)], [0.012, 0.013, 0.008], 7), 'gold', bone, smooth=80)
    parts.add(tube([(x, 0.02, z - 0.030), (x, -0.010, z - 0.066), (x, -0.055, z - 0.060), (x, -0.070, z - 0.026)], 0.008, 6), 'gold', bone, smooth=80)


def model(parts):
    leg(parts, BODY, 'black', 'white', 0.30)
    trunk(parts, 'blue', 'red', 'black')
    tails(parts, TRUNK, 'blue', 'red', 0.800, 0.400)
    buttons(parts, 4, 17)
    belt(parts, TRUNK, [(-54, 1.150), (-8, 1.000), (42, 0.825)], 0.056, 0.012, 'white', 'chest', 0.010)
    belt(parts, TRUNK, [(-126, 1.150), (-172, 1.000), (-222, 0.825)], 0.056, 0.012, 'white', 'chest', 0.010)
    # a knapsack with a blanket rolled on it
    parts.add(put(slab([(-0.150, -0.130), (0.150, -0.130), (0.150, 0.120), (-0.150, 0.120)], 0.110), (0, 0.212, 1.020)), 'stock', 'chest', bevel=0.020)
    parts.add(put(lathe([(0.0005, -0.205), (0.030, -0.205), (0.062, -0.196), (0.066, 0), (0.062, 0.196), (0.030, 0.205), (0.0005, 0.205)], 14), (0, 0.205, 1.195), (0, 90, 0)), 'red', 'chest', smooth=60)
    for s in (1, -1):
        ring = [Vector((s * 0.110, 0.205 + 0.070 * math.cos(a), 1.195 + 0.070 * math.sin(a))) for a in spread(0, 2 * math.pi, 15)]
        parts.add(strap(ring, [Vector((0, p.y - 0.205, p.z - 1.195)) for p in ring], 0.026, 0.008), 'white', 'chest', smooth=60)
    arm(parts, BODY, 'blue', 'red', 'white')
    epaulette(parts, BODY, 'red', 0.9)
    head(parts, 1.465, 0.205)
    features(parts, 1.465, 0.205, 'hair')
    # his own hair, tied behind
    parts.add(tube([(0, 0.170, 1.440), (0, 0.245, 1.370), (0, 0.250, 1.270)], [0.045, 0.040, 0.012], 10), 'hair', 'head', smooth=80)
    parts.add(shell(lambda u, v: Vector((0.214 * math.sin(u) * math.cos(v), -0.208 * math.cos(u) * math.cos(v), 1.465 + 0.216 * math.sin(v))), spread(math.radians(74), math.radians(286), 19),
                    spread(-0.55, 0.62, 7), 0.02), 'hair', 'head', smooth=80)
    for s in (1, -1):
        for k in range(2):
            parts.add(put(lathe([(0.0005, -0.050), (0.026, -0.046), (0.030, 0), (0.026, 0.046), (0.0005, 0.050)], 10), (s * 0.208, 0.0, 1.455 - 0.062 * k), (0, 0, 0)), 'hair', 'head', at=None, smooth=60)
    cocked(parts, 1.570)
    root = Vector((-0.205, -0.02, 1.640))
    for i, (turn, long) in enumerate(((0.0, 0.40), (0.35, 0.34), (-0.35, 0.32))):
        petal(parts, root, (-0.30 + turn * 0.4, 0.85, 1.0), (-1, 0, 0.3), long, 0.130, 'white', 'head', 0.2 + 0.3 * i, lift=0.18, curl=0.42, cup=0.25, rows=6)
    parts.add(put(lathe([(0.040, 0), (0.040, 0.012), (0.014, 0.020), (0.0005, 0.020)], 12), (-0.196, -0.052, 1.660), (0, -90, 0)), 'red', 'head', smooth=50)
    corkgun(parts, GRIP)


SHAPES = {}
