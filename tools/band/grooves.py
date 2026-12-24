"""What the band's clips are made of: the beat, and hands with fingers. A groove goes over eight beats at 120 to the minute; the game
plays it as fast as the song is and keeps its beats on the song's.
"""
import math

from mathutils import Vector

from gaits import add, ease
from kit import Clip, aim, euler

BEATS = 8
SECONDS = 4.0
DOWN = Vector((0, 0, -1))


def beat(t):
    return t / SECONDS * BEATS


def dip(b, late=0.0, sharp=1.6):
    """1 on every beat and 0 between."""
    return (0.5 + 0.5 * math.cos(2 * math.pi * (b - late))) ** sharp


def sway(b, over=2, late=0.0):
    """From side to side: to the left on the first of `over` beats, to the right on the one after half of them."""
    return math.cos(2 * math.pi * (b - late) / over)


def hand(side, p, f, n, elbow=None, curl=8.0, tip=None, thumb=0.0):
    """One hand. p is where the fist is, f where the fingers point, n where the palm looks, all of the left one's, mirrored for the
    right."""
    s = 1 if side == 'L' else -1

    def m(v):
        return Vector((s * v[0], v[1], v[2]))
    out = {f'hand_{side}_p': m(p), f'hand_{side}_r': aim(DOWN, Vector((-s, 0, 0)), m(f), m(n)), f'elbow_{side}_p': m(elbow or (1.2, 0.8, 0.9))}
    out[f'fing.{side}_r'] = euler(0, 0, s * curl)
    out[f'tips.{side}_r'] = euler(0, 0, s * (curl if tip is None else tip))
    out[f'thumb.{side}_r'] = euler(-thumb, 0, s * curl * 0.4)
    return out


def feet(x, y=0.0, z=0.1, turn=10.0, pitch=0.0):
    out = {}
    for side, s in (('L', 1), ('R', -1)):
        out[f'foot_{side}_p'] = (s * x, y, z)
        out[f'foot_{side}_r'] = (pitch, s * turn, 0)
    return out


def loop(name, base, *layers):
    out = Clip(name, SECONDS, loop=True)
    out.key(0, **base)
    for layer in layers:
        out.layer(lambda t, c, f=layer: f(beat(t), c))
    return out


def bounce(down, lean=0.0, late=0.0, sharp=1.6):
    """Knees give on every beat; the chest and the head come after."""
    def layer(b, c):
        add(c, 'hips_p', (0, 0, -down * dip(b, late, sharp)))
        add(c, 'chest_r', (lean * dip(b, late + 0.06, sharp), 0, 0))
    return layer


def nod(deep, late=0.10, every=1.0, sharp=1.8):
    def layer(b, c):
        add(c, 'neck_r', (deep * 0.4 * dip(b / every, late - 0.03, sharp), 0, 0))
        add(c, 'head_r', (deep * (dip(b / every, late, sharp) - 0.3), 0, 0))
    return layer


def swing(hips=0.03, roll=4.0, turn=0.0, over=4, late=0.0):
    """The weight goes from foot to foot, the shoulders against the hips."""
    def layer(b, c):
        w = sway(b, over, late)
        add(c, 'hips_p', (hips * w, 0, 0))
        add(c, 'hips_r', (0, turn * w, -roll * 0.6 * w))
        add(c, 'waist_r', (0, -turn * 0.4 * w, roll * 0.7 * w))
        add(c, 'chest_r', (0, -turn * 0.8 * w, roll * 0.8 * w))
        add(c, 'head_r', (0, -turn * 0.3 * w, -roll * 0.5 * sway(b, over, late + 0.12)))
    return layer


def tap(side, x, y, z, up=0.05, pitch=-20.0, off=0.0):
    """A foot that keeps time on its heel."""
    s = 1 if side == 'L' else -1

    def layer(b, c):
        k = 1 - dip(b + off, 0.0, 0.8)
        add(c, f'foot_{side}_p', (0, 0, up * 0.35 * k))
        add(c, f'foot_{side}_r', (pitch * k, 0, 0))
    return layer


def hop(high, every=1.0, late=0.0):
    """Off the ground between the beats."""
    def layer(b, c):
        u = (b / every - late) % 1.0
        up = high * max(0.0, math.sin(math.pi * u)) ** 0.8
        add(c, 'hips_p', (0, 0, up))
        for side in 'LR':
            add(c, f'foot_{side}_p', (0, 0, max(0.0, up * 1.25 - 0.02)))
            add(c, f'foot_{side}_r', (28 * min(1.0, up / max(high, 1e-4)), 0, 0))
    return layer


__all__ = ['BEATS', 'SECONDS', 'DOWN', 'add', 'beat', 'bounce', 'dip', 'ease', 'feet', 'hand', 'hop', 'loop', 'nod', 'sway', 'swing', 'tap']
