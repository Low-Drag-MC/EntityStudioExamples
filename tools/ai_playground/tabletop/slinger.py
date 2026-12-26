"""The slinger: a green hood with the ears through it, a forked twig and a rubber band."""
import math

from mathutils import Quaternion, Vector

import gatherer  # noqa: F401, for its dyes
import mice
from body import Human
from kit import ball, between, dye, lathe, lerp, loft, near, paint, petal, place, put, rings, shell, spread, tube
from mice import PALE, arm, girdle, head, leg, round_it, smock, tail, trunk

SAND = (0.470, 0.300, 0.165)

dye('green', (0.050, 0.170, 0.055), vein=(0.030, 0.110, 0.034), edge=(0.20, 0.38, 0.18), dirt=(0.010, 0.036, 0.012), rough=0.9, kind='cloth', scale=1.3, bump=0.2)
dye('twig', (0.260, 0.135, 0.060), vein=(0.14, 0.066, 0.026), edge=(0.52, 0.34, 0.18), dirt=(0.06, 0.028, 0.010), rough=0.7, kind='wood', bump=0.4, scale=1.6)
dye('rubber', (0.620, 0.200, 0.110), edge=(0.85, 0.42, 0.28), rough=0.5, bump=0.05)


class Slinger(Human):
    """`drawn` 0 to 1: how far the pouch has gone from the fork to the right hand."""

    def stance(self, **over):
        c = super().stance(**{k: v for k, v in over.items() if k != 'drawn_p'})
        c['drawn_p'] = Vector(over.get('drawn_p', (0, 0, 0)))
        return c

    def pose(self, c):
        out = super().pose(c)
        drawn = c['drawn_p'].x
        world, spot = {}, {}
        for bone, (_, _, parent) in self.bones.items():
            own, moved = out[bone]
            if parent is None:
                world[bone], spot[bone] = own, moved
            else:
                world[bone] = world[parent] @ own
                spot[bone] = spot[parent] + world[parent] @ (self.at[bone] - self.at[parent] + (moved or Vector()))
        # the pouch's place in the fork's space, when the right hand has it
        far = world['item.L'].inverted() @ (spot['item.R'] - spot['item.L']) - (self.at['pouch'] - self.at['item.L'])
        out['pouch'] = (Quaternion(), far * drawn + c['pouch_p'])
        return out


X, Z = 0.225, 0.570 - 0.062
FORK, TIPS = Vector((X, -0.230, Z)), (Vector((X - 0.110, -0.420, Z + 0.004)), Vector((X + 0.110, -0.420, Z + 0.004)))
POUCH = Vector((X, -0.400, Z + 0.100))
BODY = mice.mouse(kind=Slinger, extra=(('pouch', POUCH, POUCH + Vector((0, 0, 0.08)), 'item.L'),))


def model(parts):
    trunk(parts, SAND)
    head(parts, SAND, ears=1.05)
    tail(parts)
    leg(parts, BODY, None, SAND)
    arm(parts, BODY, None, SAND)
    smock(parts, 'green', low=0.450, trim='leather')
    girdle(parts, 0.640, 'leather', r=0.022)
    # ---- a bag of pebbles at the girdle
    p = round_it(118, 0.600, 1.0, 0.075)
    parts.add(put(lathe([(0.0005, -0.075), (0.050, -0.066), (0.072, -0.020), (0.060, 0.030), (0.036, 0.050), (0.048, 0.068)], 12), p), 'leather', mice.SPINE, smooth=80)
    # ---- the hood: a cap over the head, open before, with a point behind; and a little cape
    def cap(u, v):
        a = math.radians(-118 + 236 * u + 180)
        up = -0.62 + 1.55 * v
        r = 0.222 if v < 0.98 else 0.21
        x, y, z = 0.93 * r * math.cos(up) * math.sin(a), 0.98 * r * math.cos(up) * -math.cos(a), 0.88 * r * math.sin(up)
        tip = between(0.60, 1.0, v) * between(0.18, 0.42, u) * between(0.82, 0.58, u)
        return Vector((x, 0.018 + y + 0.13 * tip, 1.275 + z + 0.025 * tip))
    us, vs = spread(0, 1, 25), spread(0, 1, 11)
    parts.add(shell(cap, us, vs, 0.014), 'green', 'head', smooth=70)
    parts.add(tube([cap(0.0, v) for v in vs] + [cap(1.0, v) for v in reversed(vs[:-1])], 0.014, 6), 'leather', 'head', smooth=80)
    parts.add(tube([(0, 0.170, 1.440), (0, 0.260, 1.450), (0, 0.340, 1.395), (0, 0.385, 1.300)], [0.095, 0.066, 0.040, 0.012], 10), 'green', 'head', smooth=80)
    parts.add(put(ball(0.026, n=10, m=8), (0, 0.390, 1.280)), 'leather', 'head', smooth=80)

    def cape(u, v):
        a = 360 * u + 180
        p = round_it(a, 1.045 - 0.145 * v, 1.0, 0.030 + 0.045 * v)
        jag = 0.026 * (1 - 2 * abs((u * 10) % 1 - 0.5)) * between(0.6, 1.0, v)
        return p - Vector((0, 0, jag))
    parts.add(shell(cape, spread(0, 1, 41), spread(0, 1, 5), 0.014), 'green', 'chest', smooth=60)
    petal(parts, (0.150, 0.060, 1.420), (0.35, 0.75, 0.8), (1, -0.3, 0.2), 0.26, 0.060, 'straw', 'head', 0.6, lift=0.08, curl=0.4, cup=0.3, rows=5)
    # ---- the fork, in the left hand
    x, z = X, Z
    parts.add(tube([(x, 0.090, z), (x, 0.0, z), (x, -0.120, z), FORK], [0.026, 0.024, 0.024, 0.028], 9), 'twig', 'item.L', smooth=80)
    for s, tip in zip((-1, 1), TIPS):
        parts.add(tube([FORK + Vector((0, 0.020, 0)), FORK + Vector((s * 0.062, -0.050, 0)), Vector((tip.x, -0.330, z)), tip + Vector((0, -0.030, 0))], [0.026, 0.023, 0.020, 0.018], 8), 'twig', 'item.L', smooth=80)
        parts.add(put(lathe([(0.024, -0.016), (0.028, -0.010), (0.028, 0.010), (0.024, 0.016)], 10), tip + Vector((0, 0.010, 0)), (90, 0, 0)), 'thread', 'item.L', smooth=60)
        # the band goes from the tip to the pouch, and is drawn out with it
        a, b = tip + Vector((0, 0.010, 0.020)), POUCH + Vector((s * 0.045, 0, 0))
        way = (b - a).normalized()

        def pulled(p, a=a, b=b, way=way):
            t = min(max((p - a).dot(way) / (b - a).length, 0.0), 1.0)
            return {'item.L': 1 - t, 'pouch': t}
        parts.add(tube([a + (b - a) * t for t in spread(0, 1, 7)], 0.011, 6), 'rubber', pulled, smooth=80)
    parts.add(put(ball(0.058, 0.040, 0.034, 12, 8), POUCH), 'leather', 'pouch', smooth=80)


SHAPES = {}
