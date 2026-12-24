"""The dragon's moves the art has no take for, put together out of the poses of the takes it has.

build_dreadmaw.py adds them to the model: a leap back, a pounce, taking off, breathing fire as it flies over somebody,
diving on them, coming down, being hurt, falling dead out of the air, and the nine flights a body in the air is blended
out of.

Each is a Move: the wings, the tail, the neck and the rest of the body each play stretches of takes, one faded over
another, and on top of them come the way of the root, its pitch and roll, and bends of single bones. The art's frame is
used throughout: +Z ahead of the dragon, +X its left, +Y up; pitch is degrees nose down, bank degrees right side down.
The takes' standing poses all have the feet in the same prints, so a move leaves the ground from one and comes back to
it on another.
"""
import bisect, math

from build_zuijin import node_index, parents, qconj, qmul, qnormalize, qrot, read_accessor

FPS = 30
TOES = ('Fore_Toes.L', 'Fore_Toes.R', 'Hind_Toes.L', 'Hind_Toes.R')
HIND = TOES[2:]
# how high the toes' joints are with the feet flat
SOLE = 0.35
NECK = ('Neck_01', 'Neck_02', 'Neck_03', 'Neck_04', 'Head')
TAIL = tuple('Tail_%02d' % i for i in range(1, 11))
LEFT, UP, AHEAD = (1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0)
GROUPS = ('body', 'wings', 'tail', 'neck')


def turn(axis, degrees):
    half = math.radians(degrees) / 2
    return tuple(c * math.sin(half) for c in axis) + (math.cos(half),)


def smooth(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def slerp(a, b, u):
    dot = sum(x * y for x, y in zip(a, b))
    if dot < 0:
        b, dot = tuple(-c for c in b), -dot
    if dot > 0.9995:
        return qnormalize(tuple(x + (y - x) * u for x, y in zip(a, b)))
    angle = math.acos(dot)
    p, q = math.sin((1 - u) * angle), math.sin(u * angle)
    return qnormalize(tuple(p * x + q * y for x, y in zip(a, b)))


def curve(keys, t):
    """The value at t of (time, value) keys: a smooth curve through them that never goes past one."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = bisect.bisect_right([k[0] for k in keys], t) - 1
    slopes = [(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(keys, keys[1:])]

    def tangent(k):
        if k == 0 or k == len(keys) - 1:
            return 0.0 if keys[k][2:] == ('flat',) else slopes[0 if k == 0 else -1]
        a, b = slopes[k - 1], slopes[k]
        return 0.0 if a * b <= 0 or keys[k][2:] == ('flat',) else 2 * a * b / (a + b)

    (t0, v0), (t1, v1) = keys[i][:2], keys[i + 1][:2]
    h = t1 - t0
    u = (t - t0) / h
    return ((1 + 2 * u) * (1 - u) ** 2 * v0 + u * (1 - u) ** 2 * h * tangent(i)
            + u * u * (3 - 2 * u) * v1 + u * u * (u - 1) * h * tangent(i + 1))


class Rig:
    """The model at rest and the takes on it."""

    ROOT = 'Root'

    def __init__(self, gltf, binary):
        self.gltf, self.binary = gltf, binary
        self.parent = parents(gltf)
        self.names = [node.get('name', '') for node in gltf['nodes']]
        self.root = node_index(gltf, self.ROOT)
        below = {self.root}
        self.order = [self.root]
        for index in self.order:
            for child in gltf['nodes'][index].get('children', ()):
                below.add(child)
                self.order.append(child)
        self.rest = {i: (tuple(gltf['nodes'][i].get('translation', (0, 0, 0))),
                         qnormalize(gltf['nodes'][i].get('rotation', (0, 0, 0, 1)))) for i in below}
        self.takes = {}

    def index(self, name):
        return node_index(self.gltf, name)

    def group(self, index):
        name = self.names[index]
        if name.startswith('Wing_'):
            return 'wings'
        if name.startswith('Tail_'):
            return 'tail'
        if name.startswith('Neck_') or name in ('Head', 'Eyes', 'Jaw', 'Tongue'):
            return 'neck'
        return 'body'

    def take(self, name):
        if name not in self.takes:
            animation = next(a for a in self.gltf['animations'] if a['name'] == name)
            tracks = {}
            for channel in animation['channels']:
                sampler = animation['samplers'][channel['sampler']]
                times = [t[0] for t in read_accessor(self.gltf, self.binary, sampler['input'])]
                values = read_accessor(self.gltf, self.binary, sampler['output'])
                tracks[channel['target']['node'], channel['target']['path']] = (
                    times, values, sampler.get('interpolation', 'LINEAR'))
            self.takes[name] = tracks
        return self.takes[name]

    def local(self, take, index, t):
        tracks = self.take(take)
        place, facing = self.rest[index]
        track = tracks.get((index, 'translation'))
        if track:
            place = self.sample(track, t, lambda a, b, u: tuple(x + (y - x) * u for x, y in zip(a, b)))
        track = tracks.get((index, 'rotation'))
        if track:
            facing = qnormalize(self.sample(track, t, slerp))
        return place, facing

    @staticmethod
    def sample(track, t, mix):
        times, values, how = track
        if t <= times[0]:
            return values[0]
        if t >= times[-1]:
            return values[-1]
        i = bisect.bisect_right(times, t) - 1
        if how == 'STEP':
            return values[i]
        return mix(values[i], values[i + 1], (t - times[i]) / (times[i + 1] - times[i]))

    def frame(self, facing):
        """(heading, pitch, bank) of the root's rotation."""
        q = qmul(facing, qconj(self.rest[self.root][1]))
        x, y, z = qrot(q, AHEAD)
        heading, pitch = math.degrees(math.atan2(x, z)), -math.degrees(math.asin(max(-1.0, min(1.0, y))))
        left = qmul(qconj(turn(LEFT, pitch)), qmul(qconj(turn(UP, heading)), q))
        return heading, pitch, math.degrees(2 * math.atan2(left[2], left[3]))


class Move:
    """
    One take in the making.

    plays    stretches of takes, by group: (group, from, to, take, its start, its end, the fade), later over earlier
    bends    (bones, axis, keys): the bones turned about the axis of the dragon's own frame, each by the keyed degrees
    ahead    keys of the root's way ahead; up, of its height, where it is not planted
    pitch    keys of its pitch, None for the takes' own; bank, of its bank
    planted  (from, to): the root is as high as the lowest toes stand on the ground
    pushing  (from, to): the hind toes, pushing off, hold it where they stand along its way as well
    grounded whether there is a ground, which no toe goes under
    over     how high over that ground it starts: the body is up there already, so the root's way counts from there
    """

    def __init__(self, rig, name, seconds):
        self.rig, self.name, self.seconds = rig, name, seconds
        self.plays, self.bends, self.planted, self.pushing, self.grounded = [], [], [], None, True
        self.over = 0.0
        self.ahead, self.up, self.pitch, self.bank = [(0, 0.0)], [(0, 0.0)], None, [(0, 0.0)]

    def play(self, start, end, take, first, last, fade=0.0, groups=GROUPS):
        for group in groups:
            self.plays.append((group, start, end, take, first, last, fade))
        return self

    def bend(self, bones, axis, *keys):
        self.bends.append((bones, axis, keys))
        return self

    def pose(self, t):
        """Every bone's place and turn against its parent's, the root's own left for the way of it."""
        rig, pose = self.rig, {}
        for index in rig.order:
            group, now = rig.group(index), None
            for part, start, end, take, first, last, fade in self.plays:
                if part != group or t < start:
                    continue
                u = 1.0 if end <= start else min(1.0, (t - start) / (end - start))
                there = rig.local(take, index, first + (last - first) * u)
                share = 1.0 if fade <= 0 or now is None else smooth((t - start) / fade)
                now = there if share >= 1 else (
                    tuple(x + (y - x) * share for x, y in zip(now[0], there[0])), slerp(now[1], there[1], share))
            pose[index] = now
        _, pitch, _ = rig.frame(pose[rig.root][1])
        pitch = pitch if self.pitch is None else curve(self.pitch, t)
        tilt = qmul(turn(LEFT, pitch), turn(AHEAD, curve(self.bank, t)))
        pose[rig.root] = ((0.0, 0.0, 0.0), qmul(tilt, rig.rest[rig.root][1]))
        if self.bends:
            turned = {}
            for index in rig.order:
                above = turned.get(rig.parent.get(index), (0.0, 0.0, 0.0, 1.0)) if index != rig.root \
                    else (0.0, 0.0, 0.0, 1.0)
                whole = qmul(above, pose[index][1])
                for bones, axis, keys in self.bends:
                    if rig.names[index] in bones:
                        whole = qmul(turn(qrot(tilt, axis), curve(keys, t)), whole)
                pose[index] = (pose[index][0], qnormalize(qmul(qconj(above), whole)))
                turned[index] = whole
        return pose

    def place(self, pose, name):
        """A bone's place in a pose."""
        index = self.rig.index(name)
        at = pose[index][0]
        while index != self.rig.root:
            index = self.rig.parent[index]
            at = tuple(a + b for a, b in zip(pose[index][0], qrot(pose[index][1], at)))
        return at

    def frames(self):
        """The poses by time, the root's place in them."""
        count = round(self.seconds * FPS)
        out, held = [], None
        for i in range(count + 1):
            t = i * self.seconds / count
            pose = self.pose(t)
            ahead, up = curve(self.ahead, t), curve(self.up, t)
            if self.grounded:
                standing = SOLE - min(self.place(pose, toe)[1] for toe in TOES)
                down = any(start - 1e-6 <= t <= end + 1e-6 for start, end in self.planted)
                up = standing if down else max(up, standing)
            if self.pushing and self.pushing[0] - 1e-6 <= t <= self.pushing[1] + 1e-6:
                reach = sum(self.place(pose, toe)[2] for toe in HIND) / len(HIND)
                if held is None:
                    held = ahead + reach
                ahead = held - reach
            pose[self.rig.root] = ((0.0, up - self.over, ahead), pose[self.rig.root][1])
            out.append((t, pose))
        return out


def leap_back(rig):
    move = Move(rig, 'leap_back', 2.3)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    # down on its haunches with the wings up, off them, and down again where the art lands
    body = ('body', 'neck', 'tail')
    move.play(0, 0.40, 'intro_land', 1.44, 1.50, 0.36, body)
    move.play(0.40, 0.66, 'intro_launch', 0.0, 0.26, 0.16, body)
    move.play(0.66, 1.05, 'intro_launch', 0.26, 0.42, 0.05, body)
    move.play(0.96, 1.26, 'intro_land', 1.16, 1.40, 0.26, body)
    move.play(1.26, 2.16, 'intro_land', 1.40, 2.30, 0, body)
    move.play(0, 0.42, 'fly', 0.95, 1.22, 0.34, ('wings',))
    move.play(0.42, 0.84, 'fly', 1.22, 1.96 - 1.5, 0.0, ('wings',))
    move.play(0.42, 0.52, 'fly', 1.22, 1.5, 0, ('wings',)).play(0.52, 0.80, 'fly', 0.0, 0.42, 0, ('wings',))
    move.play(0.80, 1.16, 'fly', 0.42, 1.0, 0, ('wings',))
    move.play(1.10, 1.26, 'intro_land', 1.30, 1.40, 0.16, ('wings',))
    move.play(1.26, 2.16, 'intro_land', 1.40, 2.30, 0, ('wings',))
    move.play(1.85, 2.3, 'combat_idle', 0, 0.45, 0.42)
    move.planted, move.pushing = [(0, 0.60), (1.26, 2.3)], (0, 0.60)
    move.ahead = [(0, 0.0), (0.60, -0.55), (0.93, -5.2), (1.26, -9.6), (1.60, -10.4, 'flat'), (2.3, -10.4)]
    move.up = [(0.60, 0.55), (0.93, 2.7, 'flat'), (1.26, 0.0)]
    move.pitch = [(0, 0.0), (0.40, 2.0), (0.62, -13.0), (0.95, -15.0, 'flat'), (1.26, -3.0), (1.5, 0.0, 'flat'), (2.3, 0.0)]
    # its eyes stay on whoever it leaps from
    move.bend(NECK, LEFT, (0, 0.0), (0.40, 2.0), (0.80, 4.0), (1.15, 2.0), (1.5, 0.0))
    move.bend(TAIL[:6], LEFT, (0.40, 0.0), (0.80, -4.0), (1.20, 3.0), (1.7, 0.0))
    return move


def pounce(rig):
    move = Move(rig, 'pounce', 2.7)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    body = ('body', 'neck', 'tail')
    move.play(0, 0.55, 'intro_land', 1.44, 1.52, 0.42, body)
    move.play(0.62, 0.86, 'intro_launch', 0.0, 0.28, 0.14, body)
    move.play(0.86, 1.10, 'intro_launch', 0.28, 0.45, 0.0, body)
    move.play(1.00, 1.42, 'intro_land', 0.92, 1.36, 0.24, body)
    move.play(1.42, 2.40, 'intro_land', 1.40, 2.35, 0.04, body)
    move.play(0, 0.62, 'fly', 0.98, 1.25, 0.45, ('wings',))
    move.play(0.62, 0.74, 'fly', 1.25, 1.5, 0, ('wings',)).play(0.74, 1.02, 'fly', 0.0, 0.40, 0, ('wings',))
    move.play(1.00, 1.42, 'intro_land', 0.92, 1.36, 0.24, ('wings',))
    move.play(1.42, 2.40, 'intro_land', 1.40, 2.35, 0.04, ('wings',))
    move.play(2.15, 2.7, 'combat_idle', 0, 0.55, 0.5)
    move.planted, move.pushing = [(0, 0.80), (1.42, 2.7)], (0, 0.80)
    move.ahead = [(0, 0.0), (0.80, 0.9), (1.12, 6.0), (1.42, 10.6), (1.72, 11.6, 'flat'), (2.7, 11.6)]
    move.up = [(0.80, 0.9), (1.10, 3.1, 'flat'), (1.42, 0.0)]
    move.pitch = [(0, 0.0), (0.55, 4.0), (0.84, -14.0), (1.10, -2.0), (1.34, 13.0, 'flat'), (1.46, 5.0), (1.75, 0.0, 'flat'), (2.7, 0.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.50, -3.5), (0.84, 2.0), (1.42, -2.0), (1.8, 0.0))
    # the haunches go once from side to side before it springs
    move.bend(('Pelvis',), UP, (0.10, 0.0), (0.28, 5.0), (0.46, -5.0), (0.62, 0.0))
    move.bend(TAIL[:5], UP, (0.10, 0.0), (0.34, -7.0), (0.54, 7.0), (0.80, 0.0))
    return move


def take_off(rig):
    move = Move(rig, 'take_off', 2.4)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    body = ('body', 'neck', 'tail')
    move.play(0, 0.50, 'intro_land', 1.44, 1.50, 0.40, body)
    move.play(0.50, 0.78, 'intro_launch', 0.0, 0.30, 0.16, body)
    move.play(0.78, 1.60, 'intro_launch', 0.30, 0.95, 0, body)
    move.play(1.30, 2.4, 'fly', 0.0, 1.1, 0.55, body)
    # two hard beats to be up, a third to go
    move.play(0, 0.52, 'fly', 0.95, 1.22, 0.42, ('wings',))
    move.play(0.52, 0.64, 'fly', 1.22, 1.5, 0, ('wings',)).play(0.64, 0.92, 'fly', 0.0, 0.45, 0, ('wings',))
    move.play(0.92, 1.30, 'fly', 0.45, 1.25, 0, ('wings',))
    move.play(1.30, 1.42, 'fly', 1.25, 1.5, 0, ('wings',)).play(1.42, 1.72, 'fly', 0.0, 0.45, 0, ('wings',))
    move.play(1.72, 2.4, 'fly', 0.45, 1.1, 0, ('wings',))
    move.planted, move.pushing = [(0, 0.74)], (0, 0.74)
    move.up = [(0.74, 0.9), (1.05, 3.3), (1.60, 6.6), (2.4, 9.6)]
    move.ahead = [(0, 0.0), (0.74, 0.5), (1.10, 1.9), (1.60, 5.0), (2.4, 11.4)]
    move.pitch = [(0, 0.0), (0.50, 3.0), (0.80, -17.0), (1.25, -24.0, 'flat'), (1.9, -13.0), (2.4, -8.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.45, 3.0), (0.80, -2.0), (1.3, 2.0), (2.0, 0.0))
    return move


def fire_run(rig):
    """Straight on through the air, its head hung down and its jaws open: the way itself is its mover's."""
    move = Move(rig, 'fire_run', 3.0)
    move.grounded = False
    legs = ('body', 'neck', 'tail')
    move.play(0, 1.5, 'fly', 0, 1.5, 0, legs).play(1.5, 3.0, 'fly', 0, 1.5, 0, legs)
    move.play(0, 0.8, 'fly', 0, 0.80, 0, ('wings',)).play(0.8, 1.9, 'fly', 0.80, 0.90, 0, ('wings',))
    move.play(1.9, 2.45, 'fly', 0.90, 0.82, 0, ('wings',)).play(2.45, 3.0, 'fly', 0.82, 1.5, 0, ('wings',))
    move.pitch = [(0, 0.0), (0.6, 4.0), (2.4, 4.0), (3.0, 0.0)]
    # nearly straight down at first, so it starts short of whoever it flies at and runs on over them
    move.bend(NECK, LEFT, (0, 0.0), (0.40, -4.0), (0.82, 9.5, 'flat'), (1.10, 9.5), (2.3, 4.0), (3.0, 0.0))
    move.bend(('Jaw',), LEFT, (0.35, 0.0), (0.75, 24.0), (2.5, 24.0), (2.85, 0.0))
    return move


def dive(rig):
    """From the air onto the ground ahead: it hangs a moment, folds its wings and drops."""
    move = Move(rig, 'dive', 3.3)
    move.play(0, 0.05, 'fly', 0.5, 0.55)
    body = ('body', 'neck', 'tail')
    move.play(0, 1.0, 'fly', 0.5, 1.4, 0.0, body)
    move.play(0, 0.62, 'fly', 0.5, 1.12, 0, ('wings',)).play(0.62, 1.0, 'fly', 1.12, 1.28, 0, ('wings',))
    move.play(0.96, 1.30, 'intro_land', 0.12, 0.46, 0.26)
    move.play(1.30, 1.86, 'intro_land', 0.46, 1.06, 0)
    move.play(1.86, 2.02, 'intro_land', 1.06, 1.38, 0)
    move.play(2.02, 3.02, 'intro_land', 1.40, 2.35, 0.03)
    move.play(2.8, 3.3, 'combat_idle', 0, 0.5, 0.45)
    move.planted = [(2.02, 3.3)]
    move.over = 10.0
    move.up = [(0, 10.0), (0.55, 11.0), (1.0, 11.4, 'flat'), (1.30, 10.0), (1.60, 6.1), (1.86, 1.9), (2.02, 0.0)]
    # out of full flight: what is left of its speed carries it on as it brakes
    move.ahead = [(0, 0.0), (0.2, 2.3), (0.5, 4.2), (1.0, 5.2), (1.30, 7.2), (1.60, 12.0), (1.86, 16.4), (2.02, 18.4),
                  (2.4, 19.8, 'flat'), (3.3, 19.8)]
    move.pitch = [(0, 0.0), (0.5, -16.0), (0.95, -18.0, 'flat'), (1.28, 26.0), (1.55, 44.0, 'flat'), (1.82, 25.0), (2.02, 2.0),
                  (2.3, 0.0, 'flat'), (3.3, 0.0)]
    # looking down at them as it hangs there
    move.bend(NECK, LEFT, (0, 0.0), (0.5, 9.0), (1.0, 10.0), (1.35, 0.0))
    move.bend(('Hind_Upper.L', 'Hind_Upper.R'), LEFT, (0, 0.0), (0.5, -14.0), (1.0, -14.0), (1.3, 0.0))
    return move


def come_down(rig):
    """From six blocks up straight onto its feet, beating its wings against the fall."""
    move = Move(rig, 'come_down', 3.0)
    move.play(0, 0.05, 'fly', 0.5, 0.55)
    legs = ('body', 'neck', 'tail')
    move.play(0, 1.5, 'fly', 0.5, 1.5, 0, legs)
    move.play(1.0, 1.72, 'intro_land', 1.02, 1.38, 0.5, legs)
    move.play(0, 0.40, 'fly', 0.5, 1.25, 0, ('wings',))
    for beat in (0.40, 0.98):
        move.play(beat, beat + 0.10, 'fly', 1.25, 1.5, 0, ('wings',))
        move.play(beat + 0.10, beat + 0.34, 'fly', 0.0, 0.45, 0, ('wings',))
        move.play(beat + 0.34, beat + 0.58, 'fly', 0.45, 1.25, 0, ('wings',))
    move.play(1.56, 1.72, 'intro_land', 1.30, 1.38, 0.2, ('wings',))
    move.play(1.72, 2.72, 'intro_land', 1.40, 2.35, 0.03)
    move.play(2.5, 3.0, 'combat_idle', 0, 0.5, 0.45)
    move.planted = [(1.72, 3.0)]
    move.over = 6.0
    move.up = [(0, 6.0), (0.5, 5.5), (0.98, 4.3), (1.35, 2.7), (1.6, 1.0), (1.72, 0.0)]
    move.ahead = [(0, 0.0), (0.5, 0.35), (1.2, 0.9), (1.72, 1.1, 'flat'), (3.0, 1.1)]
    move.pitch = [(0, 0.0), (0.45, -20.0), (1.1, -24.0, 'flat'), (1.62, -9.0), (1.85, 0.0, 'flat'), (3.0, 0.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.5, 7.0), (1.2, 8.0), (1.8, 0.0))
    # its tail held up off the ground
    move.bend(TAIL[:8], LEFT, (0, 0.0), (0.5, 3.0), (1.1, 6.5), (1.5, 5.0), (1.9, 0.0))
    move.bend(('Hind_Upper.L', 'Hind_Upper.R'), LEFT, (0, 0.0), (0.6, -30.0), (1.2, -30.0), (1.6, 0.0))
    return move


def recoil(rig):
    """Struck in the head: it is thrown up and aside, and the body after it onto its haunches."""
    move = Move(rig, 'recoil', 1.5)
    move.play(0, 0.05, 'combat_idle', 0, 0.05)
    move.play(0, 0.22, 'intro_land', 1.44, 1.52, 0.18, ('body', 'wings'))
    move.play(0.22, 0.95, 'intro_land', 1.52, 2.2, 0, ('body', 'wings'))
    move.play(0.80, 1.5, 'combat_idle', 0, 0.7, 0.6)
    move.planted = [(0, 1.5)]
    move.pitch = [(0, 0.0), (0.16, -9.0, 'flat'), (0.55, -3.0), (1.1, 0.0, 'flat'), (1.5, 0.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.12, -13.0, 'flat'), (0.34, -8.0), (0.60, 3.0, 'flat'), (1.1, 0.0))
    move.bend(NECK, UP, (0, 0.0), (0.14, -9.0, 'flat'), (0.40, 4.0), (0.62, 5.0), (1.1, 0.0))
    move.bend(('Jaw',), LEFT, (0, 0.0), (0.10, 24.0), (0.50, 18.0), (1.0, 0.0))
    move.bend(TAIL[:7], UP, (0.05, 0.0), (0.30, 7.0), (0.62, -6.0), (1.1, 0.0))
    return move


def tumble(rig):
    """Dead in the air, over and over until the ground."""
    move = Move(rig, 'tumble', 1.0)
    move.grounded = False
    move.play(0, 1.0, 'intro_land', 0.46, 0.46)
    move.pitch = [(0, 34.0, 'flat'), (0.5, 40.0, 'flat'), (1.0, 34.0, 'flat')]
    move.bank = [(0, -9.0, 'flat'), (0.5, 9.0, 'flat'), (1.0, -9.0, 'flat')]
    move.bend(TAIL, UP, (0, 3.0, 'flat'), (0.5, -3.0, 'flat'), (1.0, 3.0, 'flat'))
    return move


WING_ARMS = ('Wing_Upper.L', 'Wing_Upper.R')

# the death take's body flat on the ground, one wing under it: where a collapse ends, and a rise starts
DOWN = 1.65


def collapse(rig):
    """Its strength gone: the head thrown up, then the whole of it down on its belly."""
    move = Move(rig, 'collapse', 1.6)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    move.play(0.02, 0.34, 'death', 0.12, 0.46, 0.14)
    move.play(0.34, 1.32, 'death', 0.46, DOWN, 0.06)
    move.planted = [(0, 1.6)]
    move.bend(NECK, LEFT, (0, 0.0), (0.18, -6.0), (0.50, 2.0), (0.95, 0.0), (1.30, 3.0), (1.42, -2.0), (1.6, 0.0, 'flat'))
    move.bend(NECK, UP, (0, 0.0), (0.25, -6.0), (0.60, 7.0), (1.0, 0.0), (1.6, 0.0))
    move.bend(TAIL[:7], UP, (0, 0.0), (0.45, 7.0), (0.95, -4.0), (1.4, 0.0), (1.6, 0.0))
    return move


def stunned(rig):
    """Down and out, over and over: its head rolls, its side heaves, a wing twitches."""
    move = Move(rig, 'stunned', 3.0)
    move.play(0, 3.0, 'death', DOWN, DOWN)
    move.planted = [(0, 3.0)]
    move.bend(NECK, UP, (0, 0.0), (0.75, 5.5, 'flat'), (2.25, -5.5, 'flat'), (3.0, 0.0))
    move.bend(NECK, AHEAD, (0, 0.0), (0.75, -4.0, 'flat'), (2.25, 4.0, 'flat'), (3.0, 0.0))
    move.bend(NECK, LEFT, (0, 0.0, 'flat'), (0.75, -2.2, 'flat'), (1.5, 0.0, 'flat'), (2.25, -2.2, 'flat'), (3.0, 0.0, 'flat'))
    move.bend(('Jaw',), LEFT, (0, 6.0, 'flat'), (0.75, 15.0, 'flat'), (1.5, 6.0, 'flat'), (2.25, 13.0, 'flat'), (3.0, 6.0, 'flat'))
    move.bend(WING_ARMS, AHEAD, (0, 0.0, 'flat'), (0.75, 3.0, 'flat'), (1.5, 0.0, 'flat'), (1.72, 5.0, 'flat'), (1.92, 0.0, 'flat'),
              (3.0, 0.0))
    move.bend(TAIL[3:], UP, (0, 0.0), (0.75, 4.0, 'flat'), (2.25, -4.0, 'flat'), (3.0, 0.0))
    return move


def rise(rig):
    """Up again from where it lay, and the daze shaken off."""
    move = Move(rig, 'rise', 2.0)
    move.play(0, 0.6, 'death', DOWN, DOWN)
    move.play(0.10, 0.62, 'lie_down', 2.4, 2.4, 0.50)
    move.play(0.62, 1.55, 'wake_up', 0.75, 2.0, 0.12)
    move.play(1.55, 2.0, 'combat_idle', 0, 0.45, 0.25)
    move.planted = [(0, 2.0)]
    move.bend(NECK, UP, (0.55, 0.0), (0.80, 8.0), (1.02, -8.0), (1.24, 6.0), (1.46, -3.0), (1.7, 0.0))
    move.bend(NECK, AHEAD, (0.55, 0.0), (0.84, -5.0), (1.06, 5.0), (1.28, -3.0), (1.6, 0.0))
    move.bend(TAIL[:7], UP, (0.4, 0.0), (0.90, -6.0), (1.35, 5.0), (1.9, 0.0))
    return move


def crash(rig):
    """Into something that does not give, head first and at full tilt: thrown up and back off it, and down."""
    move = Move(rig, 'crash', 1.7)
    move.play(0, 0.05, 'intro_land', 0.80, 0.80)
    move.play(0, 0.30, 'intro_land', 0.80, 1.30, 0)
    move.play(0.16, 0.42, 'death', 0.46, 0.70, 0.22)
    move.play(0.42, 1.10, 'death', 0.70, DOWN, 0)
    move.planted = [(0.62, 1.7)]
    move.up = [(0, 0.0), (0.22, 1.3, 'flat'), (0.62, 0.0)]
    move.ahead = [(0, 0.0), (0.08, 0.35), (0.35, -1.0), (0.70, -1.9), (1.1, -2.2, 'flat'), (1.7, -2.2)]
    move.pitch = [(0, 6.0), (0.12, 17.0, 'flat'), (0.40, -9.0, 'flat'), (0.72, 3.0), (0.95, 0.0, 'flat'), (1.7, 0.0)]
    # its neck driven into its shoulders, then flung up
    move.bend(NECK, LEFT, (0, 0.0), (0.08, 9.0, 'flat'), (0.32, -9.0, 'flat'), (0.72, 3.0), (0.95, 0.0), (1.7, 0.0))
    move.bend(NECK, UP, (0, 0.0), (0.10, 5.0), (0.45, -9.0), (0.95, 2.0), (1.3, 0.0), (1.7, 0.0))
    move.bend(WING_ARMS, LEFT, (0, 0.0), (0.12, 14.0), (0.45, -10.0), (0.95, 0.0))
    move.bend(TAIL[:8], LEFT, (0, 0.0), (0.14, 5.0), (0.50, -4.0), (0.95, 0.0))
    return move


def lance(rig):
    """
    Out of the air at somebody along the ground: braked and down to over the floor, beating its wings there while it takes
    its aim, still a moment, and then low and straight, jaws first, until the ground stops it.
    """
    move = Move(rig, 'lance', 7.0)
    move.play(0, 0.05, 'fly', 0.5, 0.55)
    body = ('body', 'neck', 'tail')
    move.play(0, 1.5, 'fly', 0.0, 1.5, 0, body).play(1.5, 3.0, 'fly', 0.0, 1.5, 0, body)
    move.play(0, 0.35, 'fly', 0.5, 1.25, 0, ('wings',))
    for beat in (0.35, 0.95, 1.60, 2.25):
        move.play(beat, beat + 0.10, 'fly', 1.25, 1.5, 0, ('wings',))
        move.play(beat + 0.10, beat + 0.34, 'fly', 0.0, 0.45, 0, ('wings',))
        move.play(beat + 0.34, beat + 0.60, 'fly', 0.45, 1.25, 0, ('wings',))
    # drawn back, folded: nothing of it moves
    move.play(2.80, 3.40, 'intro_land', 0.10, 0.30, 0.45)
    move.play(3.40, 3.80, 'intro_land', 0.30, 0.40, 0)
    move.play(3.80, 4.80, 'intro_land', 0.40, 0.80, 0.08)
    move.play(4.80, 5.00, 'intro_land', 0.80, 1.36, 0.06)
    move.play(5.00, 6.10, 'intro_land', 1.40, 2.35, 0.03)
    move.play(6.2, 7.0, 'combat_idle', 0, 0.8, 0.6)
    move.planted = [(5.00, 7.0)]
    move.over = 10.0
    move.up = [(0, 10.0), (0.45, 7.4), (0.9, 4.2), (1.3, 3.6), (2.6, 3.6, 'flat'), (3.4, 4.6, 'flat'), (3.80, 4.3), (4.15, 1.5),
               (4.5, 0.75, 'flat'), (4.8, 0.6), (5.00, 0.0)]
    move.ahead = [(0, 0.0), (0.3, 2.6), (0.7, 4.0), (1.1, 4.5, 'flat'), (2.8, 4.5, 'flat'), (3.4, 3.4, 'flat'), (3.80, 3.7),
                  (4.10, 9.0), (4.80, 25.0), (5.00, 27.6), (5.5, 30.6), (5.9, 31.2, 'flat'), (7.0, 31.2)]
    move.pitch = [(0, 0.0), (0.45, -22.0), (1.0, -24.0, 'flat'), (2.6, -22.0, 'flat'), (3.3, -12.0, 'flat'), (3.7, -6.0), (4.0, 24.0),
                  (4.3, 9.0), (4.8, 6.0), (5.02, -4.0), (5.5, 0.0, 'flat'), (7.0, 0.0)]
    # its eyes on them all the while, then its neck laid out straight
    move.bend(NECK, LEFT, (0, 0.0), (0.6, 6.0), (2.6, 6.0), (3.3, 5.0), (3.8, 2.0), (4.2, -3.0), (4.8, -2.0), (5.2, 0.0))
    move.bend(TAIL[:8], LEFT, (0, 0.0), (0.6, 5.0), (2.6, 5.0), (3.3, 1.0), (4.0, -3.0), (4.8, -2.0), (5.3, 0.0))
    move.bend(('Hind_Upper.L', 'Hind_Upper.R'), LEFT, (0, 0.0), (0.7, -26.0), (2.7, -26.0), (3.6, -4.0), (4.0, 0.0))
    move.bend(('Jaw',), LEFT, (3.5, 0.0), (3.9, 20.0), (4.9, 22.0), (5.3, 0.0))
    return move


def ember_cast(rig):
    """Rooted where it stands it throws its head up, and coughs fire at the sky three times."""
    move = Move(rig, 'ember_cast', 2.9)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    move.play(0, 0.50, 'lie_down', 0.0, 1.05, 0.40)
    move.play(0.50, 0.80, 'intro_breath', 0.0, 0.42, 0.24)
    move.play(0.80, 2.10, 'intro_breath', 0.42, 0.44, 0)
    move.play(2.0, 2.9, 'combat_idle', 0, 0.9, 0.6)
    move.planted = [(0, 2.9)]
    coughs = (0.85, 1.25, 1.65)
    up, jaw, chest = [(0, 0.0), (0.45, 5.0, 'flat')], [(0, 0.0), (0.6, 6.0)], [(0.4, 0.0)]
    for at in coughs:
        up += [(at - 0.12, -5.0), (at, -14.5, 'flat')]
        jaw += [(at - 0.10, 8.0), (at, 34.0, 'flat')]
        chest += [(at - 0.12, 2.5), (at, -4.0, 'flat')]
    move.bend(NECK, LEFT, *up, (1.95, -8.0), (2.5, 0.0))
    move.bend(('Jaw',), LEFT, *jaw, (2.0, 10.0), (2.4, 0.0))
    move.bend(('Chest',), LEFT, *chest, (2.1, 0.0))
    move.bend(TAIL[:7], UP, (0.3, 0.0), (0.85, 5.0), (1.25, -5.0), (1.65, 5.0), (2.3, 0.0))
    return move


def kindle(rig):
    """
    What is left of it catches: it sinks to the ground, shaking, its wings drawn in over it; then all of it is flung open
    at once, and it burns at the sky.
    """
    move = Move(rig, 'kindle', 6.4)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    body = ('body', 'neck', 'tail')
    move.play(0, 0.40, 'death', 0.12, 0.50, 0.16, body)
    move.play(0.36, 1.10, 'lie_down', 0.6, 2.3, 0.35, body)
    move.play(1.10, 2.36, 'lie_down', 2.3, 2.5, 0, body)
    move.play(0, 1.00, 'lie_down', 0.2, 2.4, 0.4, ('wings',))
    move.play(1.00, 2.36, 'lie_down', 2.4, 2.5, 0, ('wings',))
    move.play(2.36, 2.66, 'intro_breath', 0.42, 1.0, 0.18, body)
    move.play(2.66, 4.90, 'intro_breath', 1.0, 2.75, 0, body)
    move.play(2.36, 2.60, 'fly', 0.0, 0.0, 0.20, ('wings',))
    move.play(2.60, 4.80, 'fly', 0.0, 0.08, 0, ('wings',))
    move.play(4.80, 5.90, 'intro_breath', 2.75, 4.0, 0.5, body)
    move.play(4.70, 5.90, 'intro_breath', 2.75, 4.0, 0.7, ('wings',))
    move.play(5.7, 6.4, 'combat_idle', 0, 0.7, 0.6)
    move.planted = [(0, 6.4)]
    shake = [(1.0, 0.0)] + [(1.10 + 0.08 * i, (2.4 if i % 2 else -2.4) * (0.5 + i / 16.0), 'flat') for i in range(15)] + [(2.36, 0.0)]
    move.bend(NECK, UP, *shake)
    move.bend(('Spine', 'Chest'), AHEAD, *[(k[0], k[1] * 0.45) + k[2:] for k in shake])
    move.bend(WING_ARMS, LEFT, *[(k[0], k[1] * 0.9) + k[2:] for k in shake])
    move.bend(TAIL, UP, *[(k[0], -k[1] * 0.8) + k[2:] for k in shake])
    move.bend(NECK, LEFT, (0.5, 0.0), (1.2, 4.0), (2.2, 6.0), (2.45, -4.0), (2.7, 0.0))
    return move


def court_leap(rig):
    """Up and over to the middle of its ground, turned about on the way."""
    move = Move(rig, 'court_leap', 3.0)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    body = ('body', 'neck', 'tail')
    move.play(0, 0.50, 'intro_land', 1.44, 1.50, 0.40, body)
    move.play(0.50, 0.78, 'intro_launch', 0.0, 0.30, 0.16, body)
    move.play(0.78, 1.50, 'intro_launch', 0.30, 0.85, 0, body)
    move.play(1.45, 2.00, 'intro_land', 1.02, 1.38, 0.40, body)
    move.play(0, 0.52, 'fly', 0.95, 1.22, 0.42, ('wings',))
    move.play(0.52, 0.64, 'fly', 1.22, 1.5, 0, ('wings',)).play(0.64, 0.92, 'fly', 0.0, 0.45, 0, ('wings',))
    move.play(0.92, 1.36, 'fly', 0.45, 1.25, 0, ('wings',))
    move.play(1.36, 1.50, 'fly', 1.25, 1.5, 0, ('wings',)).play(1.50, 1.78, 'fly', 0.0, 0.45, 0, ('wings',))
    move.play(1.78, 2.00, 'intro_land', 1.30, 1.38, 0.2, ('wings',))
    move.play(2.00, 2.80, 'intro_land', 1.40, 2.20, 0.03)
    move.play(2.55, 3.0, 'combat_idle', 0, 0.45, 0.4)
    move.planted, move.pushing = [(0, 0.76), (2.00, 3.0)], (0, 0.76)
    move.up = [(0.76, 0.9), (1.05, 3.4), (1.42, 4.6, 'flat'), (1.75, 2.4), (2.00, 0.0)]
    move.ahead = [(0, 0.0), (0.76, 0.5), (1.2, 4.6), (1.7, 9.6), (2.00, 11.6), (2.3, 12.0, 'flat'), (3.0, 12.0)]
    move.pitch = [(0, 0.0), (0.50, 3.0), (0.80, -15.0), (1.20, -12.0), (1.60, -16.0, 'flat'), (1.95, -6.0), (2.2, 0.0, 'flat'), (3.0, 0.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.45, 3.0), (0.80, -2.0), (1.5, 6.0), (2.1, 0.0))
    move.bend(('Hind_Upper.L', 'Hind_Upper.R'), LEFT, (0.9, 0.0), (1.3, -18.0), (1.7, -14.0), (2.0, 0.0))
    return move


def brace(rig):
    """
    Its back to those it fought, its head low to what is coming: the wings go out to both sides and down, their tips on
    the ground, two walls with room behind them. It holds while the fire is on it; then it lets go, and hangs there spent.
    """
    move = Move(rig, 'brace', BRACE_SECONDS)
    move.play(0, 0.1, 'combat_idle', 0, 0.1)
    body = ('body', 'neck', 'tail')
    move.play(0, 1.20, 'lie_down', 0.3, 1.25, 0.6, body)
    move.play(1.20, 7.40, 'lie_down', 1.25, 1.25, 0, body)
    move.play(0, 0.60, 'fly', 1.1, 1.0, 0.55, ('wings',))
    move.play(0.60, 1.60, 'fly', 1.0, 0.90, 0, ('wings',))
    move.play(1.60, 7.30, 'fly', 0.90, 0.90, 0, ('wings',))
    # let go
    move.play(7.30, 8.60, 'lie_down', 1.25, 2.3, 0.5, body)
    move.play(8.60, 11.60, 'lie_down', 2.3, 2.5, 0, body)
    move.play(7.30, 8.60, 'death', 1.0, DOWN, 0.8, ('wings',))
    move.play(8.60, 11.60, 'death', DOWN, DOWN, 0, ('wings',))
    move.play(11.60, 12.8, 'wake_up', 0.6, 2.0, 0.45)
    move.play(12.8, 13.2, 'combat_idle', 0, 0.4, 0.3)
    move.planted = [(0, BRACE_SECONDS)]
    # the wings' skins swung down from level to upright, the arms up for them to reach
    move.bend(WING_ARMS, LEFT, (0.2, 0.0), (1.1, -40.0), (1.75, -72.0, 'flat'), (7.30, -72.0, 'flat'), (8.0, 0.0))
    for arm, side in (('Wing_Upper.L', 1.0), ('Wing_Upper.R', -1.0)):
        move.bend((arm,), AHEAD, (0.2, 0.0), (1.1, 14.0 * side), (1.75, 20.0 * side, 'flat'), (7.30, 20.0 * side, 'flat'), (8.0, 0.0))
    # leaned into the fire, and pushed by it
    blows = [(4.80 + 0.16 * i, (1.3 if i % 2 else -0.5), 'flat') for i in range(16)]
    move.bend(('Spine', 'Chest'), LEFT, (1.6, 0.0), (2.2, 2.0), (4.7, 2.0), *blows, (7.5, 0.0))
    move.bend(NECK, LEFT, (0.4, 0.0), (1.6, 2.0), (4.6, 2.0), (4.95, 5.0), (7.2, 5.0), (8.4, 0.0), (9.2, 1.5), (10.2, 0.0), (11.0, 1.5), (11.6, 0.0))
    move.bend(NECK, UP, (8.6, 0.0), (9.4, 3.0), (10.4, -3.0), (11.4, 0.0))
    return move


BRACE_SECONDS = 13.2


def felled(rig):
    """
    Its end under somebody's blade: struck, it is flung back out of reach, turning on them as it goes; its legs give as
    it lands, and it lies there, its head to them. The last blow comes into its neck. All of it goes up once more, on
    its hind legs, burning at the sky; then over, and down where the death take leaves it.
    """
    move = Move(rig, 'felled', FELLED_SECONDS)
    body = ('body', 'neck', 'tail')
    move.play(0, 0.05, 'combat_idle', 0, 0.05)
    move.play(0, 0.22, 'intro_land', 1.44, 1.52, 0.16, body)
    move.play(0.22, 0.60, 'intro_land', 1.52, 1.56, 0, body)
    move.play(0.58, 0.92, 'intro_launch', 0.0, 0.26, 0.20, body)
    move.play(0.92, 1.30, 'intro_launch', 0.26, 0.42, 0.05, body)
    move.play(1.22, 1.60, 'intro_land', 1.16, 1.40, 0.26, body)
    move.play(0, 0.22, 'intro_land', 1.44, 1.52, 0.16, ('wings',))
    move.play(0.30, 0.74, 'fly', 0.95, 1.22, 0.36, ('wings',))
    move.play(0.74, 0.84, 'fly', 1.22, 1.5, 0, ('wings',)).play(0.84, 1.14, 'fly', 0.0, 0.42, 0, ('wings',))
    move.play(1.14, 1.50, 'fly', 0.42, 1.0, 0, ('wings',))
    move.play(1.44, 1.60, 'intro_land', 1.30, 1.40, 0.16, ('wings',))
    # down on its feet, and on down
    move.play(1.60, 1.95, 'intro_land', 1.40, 1.62, 0)
    move.play(1.88, 2.68, 'death', 0.46, DOWN, 0.24)
    move.planted, move.pushing = [(0, 0.92), (1.60, FELLED_SECONDS)], (0, 0.92)
    move.ahead = [(0, 0.0), (0.58, -0.35), (0.92, -0.9), (1.26, -5.4), (1.60, -9.6), (1.95, -10.4, 'flat'), (FELLED_SECONDS, -10.4)]
    move.up = [(0.92, 0.55), (1.26, 2.5, 'flat'), (1.60, 0.0)]
    move.pitch = [(0, 0.0), (0.15, -9.0, 'flat'), (0.52, -5.0), (0.74, 1.0), (0.95, -13.0), (1.28, -15.0, 'flat'), (1.60, -2.0),
                  (1.85, 0.0, 'flat'), (FELLED_SECONDS, 0.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.12, -13.0, 'flat'), (0.52, -9.0), (0.80, 1.0), (1.25, 4.0), (1.60, 0.0), (1.80, -5.0, 'flat'),
              (2.30, 2.0), (2.60, 3.0), (2.74, -1.5), (2.95, 0.0, 'flat'))
    move.bend(NECK, UP, (0, 0.0), (0.14, -9.0, 'flat'), (0.55, 4.0), (0.95, 0.0, 'flat'))
    move.bend(('Jaw',), LEFT, (0, 0.0), (0.10, 26.0), (0.70, 14.0), (1.20, 0.0), (1.90, 16.0), (2.65, 0.0, 'flat'))
    move.bend(TAIL[:7], UP, (0.05, 0.0), (0.30, 7.0), (0.62, -4.0), (1.60, 0.0), (2.20, 5.0), (2.80, 0.0, 'flat'))
    return done_for(move)


def shot_down(rig):
    """
    Its end by an arrow in the air: thrown up by it with its wings flung open, then over and down, turning as it falls,
    into the ground breast first, along it and still. What follows is felled's.
    """
    move = Move(rig, 'shot_down', FELLED_SECONDS)
    body = ('body', 'neck', 'tail')
    move.play(0, 0.05, 'fly', 0.0, 0.05)
    move.play(0, 0.30, 'intro_breath', 0.42, 0.60, 0.14, ('neck',))
    move.play(0, 0.34, 'fly', 0.0, 0.05, 0.12, ('wings',))
    move.play(0.30, SHOT_LANDS, 'intro_land', 0.46, 0.80, 0.34)
    move.play(SHOT_LANDS, SHOT_LANDS + 0.26, 'intro_land', 0.80, 1.30, 0.05)
    move.play(SHOT_LANDS + 0.14, SHOT_LANDS + 0.40, 'death', 0.46, 0.70, 0.22)
    move.play(SHOT_LANDS + 0.40, SHOT_LANDS + 1.10, 'death', 0.70, DOWN, 0)
    move.planted = [(SHOT_LANDS + 0.50, FELLED_SECONDS)]
    move.over = SHOT_OVER
    move.up = [(0, SHOT_OVER), (0.24, SHOT_OVER + 0.5, 'flat'), (0.55, SHOT_OVER - 1.4), (0.95, SHOT_OVER - 5.6),
               (SHOT_LANDS, 0.0), (SHOT_LANDS + 0.18, 0.8, 'flat'), (SHOT_LANDS + 0.50, 0.0)]
    move.ahead = [(0, 0.0), (0.24, -0.6, 'flat'), (0.70, 0.8), (SHOT_LANDS, 3.6), (SHOT_LANDS + 0.45, 5.4),
                  (SHOT_LANDS + 1.0, 6.0, 'flat'), (FELLED_SECONDS, 6.0)]
    move.pitch = [(0, 0.0), (0.18, -24.0, 'flat'), (0.55, 4.0), (1.0, 34.0, 'flat'), (SHOT_LANDS, 20.0), (SHOT_LANDS + 0.14, 13.0),
                  (SHOT_LANDS + 0.42, -6.0, 'flat'), (SHOT_LANDS + 0.80, 0.0, 'flat'), (FELLED_SECONDS, 0.0)]
    move.bank = [(0, 0.0), (0.20, 14.0), (0.66, 46.0, 'flat'), (SHOT_LANDS, 12.0), (SHOT_LANDS + 0.45, 0.0, 'flat'), (FELLED_SECONDS, 0.0)]
    move.bend(NECK, LEFT, (0, 0.0), (0.12, -12.0, 'flat'), (0.60, -3.0), (SHOT_LANDS, -5.0), (SHOT_LANDS + 0.10, 7.0, 'flat'),
              (SHOT_LANDS + 0.36, -8.0, 'flat'), (SHOT_LANDS + 0.80, 3.0), (2.74, -1.5), (2.95, 0.0, 'flat'))
    move.bend(NECK, UP, (0, 0.0), (0.18, 7.0, 'flat'), (0.75, -6.0, 'flat'), (SHOT_LANDS + 0.20, 3.0), (2.40, 0.0, 'flat'))
    move.bend(WING_ARMS, LEFT, (SHOT_LANDS - 0.2, 0.0), (SHOT_LANDS + 0.10, 14.0, 'flat'), (SHOT_LANDS + 0.42, -9.0, 'flat'),
              (SHOT_LANDS + 0.95, 0.0, 'flat'))
    move.bend(('Jaw',), LEFT, (0, 0.0), (0.12, 28.0, 'flat'), (0.80, 16.0), (SHOT_LANDS + 0.10, 2.0), (SHOT_LANDS + 0.36, 18.0), (2.65, 0.0, 'flat'))
    move.bend(TAIL, UP, (0, 0.0), (0.40, 6.0), (0.85, -7.0), (SHOT_LANDS + 0.10, 4.0), (SHOT_LANDS + 0.70, -3.0), (2.80, 0.0, 'flat'))
    return done_for(move)


def done_for(move):
    """
    What they lie there and die by, the same whatever brought them down: its head comes up, the last blow lands, and it
    rears and falls.
    """
    body = ('body', 'neck', 'tail')
    move.play(2.68, FELLED_STRUCK, 'death', DOWN, DOWN)
    # thrown open by the blow
    move.play(FELLED_STRUCK + 0.06, 5.14, 'intro_breath', 0.42, 1.0, 0.40, body)
    move.play(5.14, 6.10, 'intro_breath', 1.0, 1.9, 0, body)
    move.play(FELLED_STRUCK + 0.06, 5.00, 'fly', 0.0, 0.0, 0.34, ('wings',))
    move.play(5.00, 6.10, 'fly', 0.0, 0.06, 0, ('wings',))
    move.play(6.06, 7.10, 'death', 0.60, DOWN, 0.80)
    move.play(7.10, FELLED_SECONDS, 'death', DOWN, 3.0, 0)
    # its head comes up off the ground, and goes down again
    move.bend(NECK, LEFT, (2.95, 0.0, 'flat'), (3.62, -5.0, 'flat'), (4.20, -0.5), (FELLED_STRUCK, 0.0),
              (FELLED_STRUCK + 0.07, 5.0, 'flat'), (4.86, -8.0), (5.20, -2.0), (6.05, -3.0), (6.45, -4.0), (7.02, 3.0),
              (7.16, -1.5), (7.40, 0.0, 'flat'), (FELLED_SECONDS, 0.0))
    move.bend(NECK, UP, (2.70, 0.0, 'flat'), (3.20, 3.0), (3.75, -3.0), (4.30, 0.0), (4.80, 0.0),
              *[(5.00 + 0.13 * i, 3.4 if i % 2 else -3.4, 'flat') for i in range(9)], (6.30, 0.0))
    move.bend(('Jaw',), LEFT, (1.90, 0.0, 'flat'), (2.65, 4.0, 'flat'), (3.20, 8.0), (3.62, 20.0, 'flat'), (4.20, 6.0),
              (FELLED_STRUCK, 6.0), (4.72, 30.0, 'flat'), (6.10, 26.0), (7.05, 12.0), (7.30, 3.0, 'flat'), (FELLED_SECONDS, 3.0))
    move.bend(('Spine', 'Chest'), AHEAD, (4.80, 0.0), *[(4.98 + 0.13 * i, 1.5 if i % 2 else -1.5, 'flat') for i in range(9)], (6.30, 0.0))
    move.bend(TAIL[:7], UP, (4.52, 0.0, 'flat'), (4.85, 9.0), (5.35, -9.0), (5.80, 7.0), (6.60, 0.0))
    return move


# the last blow is into its neck, or down on it, so long into the take
FELLED_SECONDS, FELLED_STRUCK = 8.0, 4.5
# shot out of the air: in the ground so long into the take, and from so high
SHOT_LANDS, SHOT_OVER = 1.30, 10.0


CLIMB, BANK = 24.0, 36.0
FLIGHT_SECONDS = 3.0


def flight(rig, name, climb, bank):
    """
    Three seconds of flight, over and over: beating its wings twice as it climbs, once and then gliding on the level,
    gliding all the way down; leaned over and bent into the turn it is in.
    """
    move = Move(rig, name, FLIGHT_SECONDS)
    move.grounded = False
    legs = ('body', 'neck', 'tail')
    if climb > 0:
        move.play(0, 1.5, 'fly', 0, 1.5).play(1.5, 3.0, 'fly', 0, 1.5)
    elif climb == 0:
        move.play(0, 1.5, 'fly', 0, 1.5, 0, legs).play(1.5, 3.0, 'fly', 0, 1.5, 0, legs)
        move.play(0, 0.8, 'fly', 0, 0.80, 0, ('wings',)).play(0.8, 1.7, 'fly', 0.80, 0.90, 0, ('wings',))
        move.play(1.7, 2.35, 'fly', 0.90, 0.82, 0, ('wings',)).play(2.35, 3.0, 'fly', 0.82, 1.5, 0, ('wings',))
    else:
        move.play(0, 1.5, 'fly', 0, 1.5, 0, legs).play(1.5, 3.0, 'fly', 0, 1.5, 0, legs)
        move.play(0, 1.5, 'fly', 0.84, 0.92, 0, ('wings',)).play(1.5, 3.0, 'fly', 0.92, 0.84, 0, ('wings',))
    move.pitch = [(0, -climb * CLIMB if climb > 0 else -climb * CLIMB * 0.8), (3, -climb * CLIMB if climb > 0 else -climb * CLIMB * 0.8)]
    move.bank = [(0, bank * BANK), (3, bank * BANK)]
    # leaned right it turns right: its head leads and its tail trails round
    move.bend(NECK, UP, (0, -bank * 4.5), (3, -bank * 4.5))
    move.bend(TAIL[:8], UP, (0, bank * 4.0), (3, bank * 4.0))
    move.bend(NECK, AHEAD, (0, -bank * 4.0), (3, -bank * 4.0))
    return move


FLIGHTS = {'fly_%s_%s' % (height, side): (climb, bank)
           for height, climb in (('up', 1), ('level', 0), ('down', -1))
           for side, bank in (('left', -1), ('ahead', 0), ('right', 1))}


def moves(gltf, binary):
    rig = Rig(gltf, binary)
    made = [make(rig) for make in (leap_back, pounce, take_off, fire_run, dive, come_down, recoil, tumble, collapse,
                                   stunned, rise, crash, lance, ember_cast, kindle, court_leap, brace, felled, shot_down)]
    return made + [flight(rig, name, *way) for name, way in FLIGHTS.items()]


def slip(move, frames):
    """How far a foot slides over the ground it stands on, blocks."""
    worst = 0.0
    for start, end in move.planted:
        for toe in TOES:
            stood = [at for at in (move.place(pose, toe) for t, pose in frames if start <= t <= end) 
                     if at[1] + move.over < SOLE + 0.06]
            worst = max([worst] + [math.dist((at[0], at[2]), (stood[0][0], stood[0][2])) for at in stood])
    return worst
