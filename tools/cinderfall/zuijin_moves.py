"""The blade's one move the art has no take for, put together out of the poses of the takes it has.

build_zuijin.py adds it to the model: the leap its finisher ends with, out of the charge's last pose, up and over with
the blade behind the head, and down into the moon drop's landing. Made as the dragon's are (dreadmaw_moves.py), in the
same frame: +Z ahead of the wielder, +X their left, +Y up.

The way ahead is the root's, which carries the body; the way up is the hips', in the pose alone: the body the game moves
stays on the ground.
"""
from build_dreadmaw import add
from build_zuijin import read_glb, write_glb
from dreadmaw_moves import LEFT, Move, Rig, curve

LOW, HIGH = ('low',), ('high',)
LEAP_SECONDS, LEAP_LEAVES, LEAP_LANDS = 0.94, 0.18, 0.80
# how far the leap goes by itself, blocks; the montage's warp bends it to where it has to end
LEAP_FAR, LEAP_HIGH = 5.5, 2.1
SPINE = ('spine', 'chest')


class Wielder(Rig):
    ROOT = 'root'

    def group(self, index):
        name = self.names[index]
        return 'low' if name in ('root', 'hips') or '_leg_' in name or name.startswith('foot') else 'high'


class Leap(Move):
    """A move whose height is the hips'."""

    def __init__(self, rig, name, seconds):
        super().__init__(rig, name, seconds)
        self.grounded = False
        self.lift = [(0, 0.0)]

    def pose(self, t):
        pose = super().pose(t)
        hips = self.rig.index('hips')
        (x, y, z), facing = pose[hips]
        pose[hips] = ((x, y + curve(self.lift, t), z), facing)
        return pose


def leap(rig):
    move = Leap(rig, 'zj_leap', LEAP_SECONDS)
    move.play(0, 0.05, 'zj_charge', 1.5, 1.5, 0, LOW + HIGH)
    # down on its heels, off them in a stride, its feet together again for the ground
    move.play(0.01, LEAP_LEAVES, 'zj_charge', 0.6, 0.6, 0.15, LOW)
    move.play(LEAP_LEAVES, 0.56, 'zj_run', 0.10, 0.10, 0.16, LOW)
    move.play(0.54, LEAP_LANDS, 'zj_release', 0.5, 0.5, 0.24, LOW)
    move.play(0.52, LEAP_LANDS, 'zj_release', 0.12, 0.5, 0.06, HIGH)
    move.play(LEAP_LANDS, LEAP_SECONDS, 'zj_release', 0.5, 0.5, 0, LOW + HIGH)
    move.ahead = [(0.14, 0.0), (LEAP_LEAVES, 0.12), (LEAP_LANDS, LEAP_FAR), (LEAP_SECONDS, LEAP_FAR)]
    move.lift = [(LEAP_LEAVES - 0.03, 0.0), (0.30, 1.35), (0.47, LEAP_HIGH, 'flat'), (0.64, 1.45), (LEAP_LANDS, 0.0)]
    # drawn back like a bow, then over it
    move.bend(SPINE, LEFT, (0, 0.0), (0.14, 10.0, 'flat'), (0.42, -13.0, 'flat'), (0.64, 8.0), (LEAP_LANDS, 0.0))
    move.bend(('upper_leg_l', 'upper_leg_r'), LEFT, (LEAP_LEAVES, 0.0), (0.42, 14.0, 'flat'), (0.66, -16.0), (LEAP_LANDS, 0.0))
    move.bend(('lower_leg_l', 'lower_leg_r'), LEFT, (LEAP_LEAVES, 0.0), (0.42, 28.0, 'flat'), (0.70, 0.0))
    return move


def add_moves(path):
    gltf, binary = read_glb(path)
    binary = bytearray(binary)
    add(gltf, binary, [leap(Wielder(gltf, binary))])
    gltf['buffers'][0]['byteLength'] = len(binary)
    write_glb(path, gltf, binary)
