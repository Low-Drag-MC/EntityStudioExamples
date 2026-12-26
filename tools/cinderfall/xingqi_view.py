"""The bow XingQi's takes as its wielder sees them, one for each of the art's that is played, as long as it, the string
where that one has it: the timelines of the moves are the same for both.

Aimed, the arrow lies along the view just under the crosshair; the bow is canted over for its limbs to be in the view,
and its string is all but behind them. Not quite: seen from right behind, a bow that points at the crosshair is across it.
The rest of the time it is carried on the left, out of the middle.
"""
import math

import numpy as np

from first_person import EYE, View, pose

FPS = 60
# the bow's grip from the eye, left, up and ahead; where its arrow points, {az} to the left of ahead and {el} up; how far
# its top leans to the left; the right hand on the string, 0 to 1, and where it is when it is not; how far the left arm is
# raised
CHANNELS = ('x', 'y', 'z', 'az', 'el', 'cant', 'nock', 'fx', 'fy', 'fz', 'up')


def pointing(az, el, cant):
    """The turn of the bow's bone, +Z the way its arrow goes and +Y its top."""
    az, el, cant = (math.radians(v) for v in (az, el, cant))
    ahead = np.array([math.cos(el) * math.sin(az), math.sin(el), math.cos(el) * math.cos(az)])
    left = np.array([math.cos(az), 0, -math.sin(az)])
    top = math.cos(cant) * np.cross(ahead, left) + math.sin(cant) * left
    return np.column_stack([np.cross(top, ahead), top, ahead])


def held(arms, c):
    grip = EYE + np.array([c['x'], c['y'], c['z']])
    turned = pointing(c['az'], c['el'], c['cant'])
    string = grip + turned[:, 2] * c['string']
    # a fist is as wide as the arm: the arrow goes over the one, and the other hangs from the string by its fingers
    drawing = string - turned[:, 2] * 0.05 - pointing(c['az'], c['el'], 0)[:, 1] * 0.14
    loose = EYE + np.array([c['fx'], c['fy'], c['fz']])
    arms.reach('l', grip - turned[:, 1] * 0.15, (0.75, -0.9 + 0.7 * c['up'], -0.2), c['up'])
    arms.reach('r', loose + (drawing - loose) * c['nock'], (0.9, -0.55, -0.4))
    arms.hold('grip_l', 'XingQi', grip, turned)
    if 'StringCenter' in arms.rig.index:
        arms.put('StringCenter', turned, string)


# the arrow over the middle of the bow, its limb over to the right of the crosshair
AIM = pose(x=0.10, y=-0.20, z=1.05, az=-2, el=0.6, cant=-42, nock=1, fx=-0.30, fy=-0.52, fz=0.34, up=0)
FULL = pose(AIM, y=-0.19, z=1.08, cant=-46)
HOLD = pose(AIM, x=0.56, y=-0.42, z=0.92, az=16, el=-2, cant=-8, nock=0, fx=-0.46, fy=-0.72, fz=0.30)
# where the drawing hand is just as it has let go, and past it
LET_GO, FLUNG = pose(fx=-0.02, fy=-0.30, fz=0.42), pose(fx=-0.30, fy=-0.30, fz=0.16)


class Bow:
    """The takes, {strings} being where the art's have the string: by name, along the bow's own way, a value a frame."""

    def __init__(self, strings):
        self.strings = strings

    def take(self, name, frames, keys, shake=None, string=None, **more):
        """One in place of the art's {name}, or of {string}; {keys} by its frames."""
        values = self.strings[string or 'xq_' + name]

        def strung(t, c):
            c['string'] = float(np.interp(t * FPS, np.arange(len(values)), values))
            if shake:
                shake(t, c)
        assert string or len(values) == frames + 1, name
        return View('xq_fp_' + name, frames / FPS, [(frame / FPS, at) for frame, at in keys], CHANNELS, held, shake=strung, **more)

    def lets_go(self, name):
        """The last frame the string of the art's {name} is held at."""
        values = np.array(self.strings['xq_' + name])
        return int(np.argmax(np.diff(values)))

    def loosed(self, at, held_at, kick, settled, frames, low=HOLD):
        """Keys from the frame {at} that lets go: the bow thrown on by it, the hand back, and both lowered."""
        flung = pose(kick, nock=0, **FLUNG)
        return [(at, held_at), (at + 0.5, pose(held_at, nock=0, **LET_GO)), (at + 3, flung), (settled, pose(held_at, nock=0, y=held_at['y'] - 0.02, **FLUNG)),
                (frames, low)]

    def quick(self, which, frames):
        """Up onto the view and half drawn: one after another, each from where the last left the bow."""
        cant = (-40, -30, -52)[which]
        aim = pose(AIM, x=(0.10, 0.05, 0.12)[which], cant=cant)
        name = 'quick_%d' % (which + 1)
        at = self.lets_go(name)
        start = HOLD if which == 0 else pose(AIM, y=-0.23, nock=0, **FLUNG)
        nocked = pose(AIM, x=aim['x'] + 0.08, y=-0.25, z=0.99, az=5, el=-1, cant=cant + 12)
        kick = pose(aim, z=1.13, y=-0.17, el=3.5, cant=cant - 6)
        return self.take(name, frames, [(0, start), (5, nocked), (at - 2, aim)] + self.loosed(at, pose(aim, z=1.055), kick, at + 9, frames))

    def draw_full(self):
        return self.take('draw_full', 54, [(0, HOLD), (8, pose(AIM, x=0.18, y=-0.25, z=0.99, az=5, el=-1, cant=-30)), (24, AIM), (32, AIM), (54, FULL)])

    def hold_full(self):
        def tremble(t, c):
            a = 2 * math.pi * t / 1.6
            c['y'] += 0.003 * math.sin(a) + 0.0012 * math.sin(9 * a)
            c['x'] += 0.0012 * math.sin(11 * a + 1.0)
            c['cant'] += 0.5 * math.sin(2 * a + 0.4)
        return self.take('hold_full', 96, [(0, FULL), (96, FULL)], tremble, loop=True)

    def release(self, name, frames, held_at, kick, settled):
        return self.take(name, frames, self.loosed(0, held_at, kick, settled, frames))

    def hunt_draw(self):
        """Taken low and upright, swept up and over on its side as it is drawn."""
        low = pose(AIM, x=0.24, y=-0.38, z=0.92, az=16, el=-8, cant=14)

        def strain(t, c):
            much = max(0.0, t * FPS / 75 - 0.5) * 2
            c['y'] += 0.003 * much * math.sin(2 * math.pi * 7 * t)
            c['x'] += 0.002 * much * math.sin(2 * math.pi * 8.3 * t + 1)
        return self.take('hunt_draw', 75, [(0, HOLD), (13, low), (18, low), (38, pose(AIM, y=-0.10, el=5, cant=-30)), (56, GREAT), (75, pose(GREAT, y=-0.185))], strain)

    def hunt_release(self):
        at = self.lets_go('hunt_release')
        kick = pose(GREAT, z=1.22, y=-0.10, el=9, cant=-80)
        great = pose(GREAT, y=-0.185)
        return self.take('hunt_release', 116, [(0, great)] + self.loosed(at, great, kick, 24, 52) + [(116, HOLD)])

    def skyfall(self):
        """The arrow drawn up out of the ground and sent straight up, the bow over the view."""
        at = self.lets_go('skyfall')
        ground = pose(HOLD, x=0.30, y=-0.52, z=0.90, az=8, el=-24, cant=-34, fx=-0.12, fy=-0.62, fz=0.58)
        taken = pose(ground, x=0.20, y=-0.46, el=-6, cant=-44, nock=1)
        over = pose(AIM, x=0.10, y=0.24, z=0.94, az=2, el=66, cant=-84, up=1)
        kick = pose(over, y=0.32, z=0.96, el=72)
        return self.take('skyfall', 215, [(0, HOLD), (20, pose(ground, y=-0.48)), (30, ground), (40, taken), (62, pose(over, y=0.12, el=50, cant=-74, up=0.7)), (82, over)]
                         + self.loosed(at, pose(over, y=0.25), kick, 118, 140) + [(215, HOLD)])

    def equip(self):
        """Up from the back over the left side."""
        slung = pose(HOLD, x=0.86, y=-0.70, z=0.40, az=96, el=-40, cant=50)
        return self.take('equip', 28, [(0, slung), (13, pose(HOLD, y=-0.34, z=0.97, az=30, el=4, cant=-20)), (22, pose(HOLD, y=-0.43)), (28, HOLD)])

    def drawn_in(self, name, frames, back, string):
        """Held close as the ground goes by, whichever way."""
        close = pose(HOLD, x=0.50, y=-0.46, z=0.74, az=38, el=-14, cant=-44)
        return self.take(name, frames, [(0, HOLD), (6, close), (back, pose(close, cant=-50)), (frames, HOLD)], string=string)

    def hold(self):
        return self.take('hold', 216, [(0, HOLD), (104, pose(HOLD, y=-0.429, cant=-8.6)), (216, HOLD)], string='xq_equip', loop=True)

    def run(self):
        """Sprinting: lower and over on its side, swung with the stride."""
        low = pose(HOLD, x=0.55, y=-0.47, z=0.88, az=30, el=-12, cant=-34)

        def swung(t, c):
            a = 2 * math.pi * t / 0.6
            c['x'] += 0.020 * math.cos(a)
            c['y'] += -0.018 * math.cos(2 * a + 0.5)
            c['z'] += 0.03 * math.cos(a + 0.6)
            c['cant'] += 3.0 * math.cos(a - 0.5)
        return self.take('run', 36, [(0, low), (36, low)], swung, string='xq_equip', loop=True)


# the great arrow's: the bow all but level
GREAT = pose(AIM, y=-0.19, z=1.10, cant=-68)


def takes(strings):
    bow = Bow(strings)
    # let go in full, the bow falls forward in the hand
    thrown = pose(FULL, z=1.20, y=-0.15, el=8, cant=-54)
    return [bow.hold(), bow.run(), bow.equip(), bow.quick(0, 33), bow.quick(1, 33), bow.quick(2, 42), bow.draw_full(), bow.hold_full(),
            bow.release('release_half', 28, AIM, pose(AIM, z=1.13, y=-0.17, el=3.5, cant=-48), 11), bow.release('release_full', 39, FULL, thrown, 17),
            bow.release('counter', 38, FULL, pose(thrown, cant=-64, el=11), 18), bow.hunt_draw(), bow.hunt_release(), bow.skyfall(),
            bow.drawn_in('dash', 31, 16, 'xq_equip'), bow.drawn_in('phase', 26, 14, 'xq_equip')]
