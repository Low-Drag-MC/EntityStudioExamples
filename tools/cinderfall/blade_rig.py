"""Poses the built-in player with the blade ZuiJin in its hands, for the takes of zuijin_moves.py.

A take is keyed on what an animator thinks in, not on bones: where the hips are, how the hips and the chest are turned,
where the feet stand and when each steps, where the right fist is around the chest, where the blade points and which way
its edge faces. Legs and arms follow by two-bone IK. The frame is the art's: +Z ahead of the wielder, +X their left,
+Y up; blocks and degrees.
"""
import math

import numpy as np
from scipy.interpolate import PchipInterpolator
from scipy.spatial.transform import Rotation

FPS = 60
UPPER_LEG, LOWER_LEG, ANKLE = 0.3515625, 0.234375, 0.1171875
UPPER_ARM, FOREARM = 0.234375, 0.322
TOE = 0.117
# the left fist's place on the handle, below the right one
SECOND_HAND = 0.27
# the blade from the guard to the tip, along its bone
TIP = 2.27
# the blade's belly and back between the two, in its bone's space: what must stay out of the ground
OUTLINE = np.array([
    (0, 0.1, -0.206), (0, 0.1, 0.206), (0, 0.3, -0.176), (0, 0.3, 0.176), (0, 0.5, -0.024), (0, 0.5, 0.031),
    (0, 0.7, -0.087), (0, 0.7, 0.092), (0, 0.9, -0.078), (0, 0.9, 0.097), (0, 1.1, 0.011), (0, 1.1, 0.078),
    (0, 1.3, -0.062), (0, 1.3, 0.106), (0, 1.5, -0.038), (0, 1.5, 0.123), (0, 1.7, -0.01), (0, 1.7, 0.144),
    (0, 1.9, 0.026), (0, 1.9, 0.171), (0, 2.1, 0.06), (0, 2.1, 0.2), (0, 2.3, 0.108), (0, 2.3, 0.2),
    (0, 2.27, 0.198)])
X, Y, Z = np.eye(3)

# hips: where, and how turned (yaw to the left, lean ahead, bank to the right); the chest the same, in the world's
# directions rather than the hips'; the head's look; the right fist around the chest: angle to the left of ahead, how
# far out, how high; the blade: where it points, and where its edge faces across that: 0 to the left, 90 up, 180 to the
# right, -90 down; two: the left hand on the handle; the left fist when it is not, and how the whole body is spun
CHANNELS = ('hx hy hz hyaw hlean hbank cyaw clean cbank lyaw lpitch ha hr hh az el edge two fa fr fh spin').split()
HIPS = ('hx', 'hy', 'hz', 'hyaw', 'hlean', 'hbank')
HEAD = ('lyaw', 'lpitch')
BLADE = ('az', 'el', 'edge')
FREE = ('fa', 'fr', 'fh')


def rx(deg):
    s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(deg):
    s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(deg):
    s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def unit(v):
    return v / max(np.linalg.norm(v), 1e-9)


def smooth(t, a, b):
    u = min(1.0, max(0.0, (t - a) / (b - a)))
    return u * u * (3 - 2 * u)


def turned(yaw, lean, bank):
    return ry(yaw) @ rx(lean) @ rz(bank)


def between(a, b, share):
    return Rotation.from_rotvec(share * Rotation.from_matrix(b @ a.T).as_rotvec()).as_matrix() @ a


def bone_along(down, front):
    """A limb's bone: its -Y along the limb, its +Z as near to {front} as that leaves."""
    y = -down
    z = unit(front - y * (front @ y))
    return np.column_stack([np.cross(y, z), y, z])


def two_bones(root, goal, first, second, pole):
    """The middle joint's and the end's places, the middle one toward {pole}; the end as near the goal as it reaches."""
    way = goal - root
    far = np.linalg.norm(way)
    reach = min(max(far, 0.12), first + second - 0.002)
    axis = unit(way)
    pole = unit(pole - axis * (pole @ axis))
    along = (reach * reach + first * first - second * second) / (2 * reach)
    out = math.sqrt(max(0.0, first * first - along * along))
    return root + axis * along + pole * out, root + axis * reach


class Step:
    """One foot put down elsewhere: lifted at {start}, down at {end}. {carried}: it goes with the body meanwhile, as in a
    glide, rather than over the ground."""

    def __init__(self, foot, start, end, x, z, yaw=0.0, high=0.1, carried=False):
        self.foot, self.start, self.end, self.x, self.z, self.yaw, self.high = foot, start, end, x, z, yaw, high
        self.carried = carried


class Take:
    """keys: (second, pose); a pose is a dict of every channel. way: (second, blocks ahead)."""

    def __init__(self, name, seconds, keys, feet, steps=(), way=((0, 0.0),), loop=False, lead=1.0, shake=None):
        self.name, self.seconds, self.loop, self.lead = name, seconds, loop, lead
        self.feet, self.steps, self.shake = feet, sorted(steps, key=lambda s: s.start), shake
        times = [key[0] for key in keys]
        rows = np.array([[key[1][c] for c in CHANNELS] for key in keys], float)
        if len(times) == 1:
            times, rows = [0, seconds], np.vstack([rows, rows])
        self.curve = PchipInterpolator(times, rows, axis=0, extrapolate=False)
        self.first, self.last = times[0], times[-1]
        way = list(way) if len(way) > 1 else [(0, way[0][1]), (seconds, way[0][1])]
        self.way = PchipInterpolator([w[0] for w in way], [w[1] for w in way], extrapolate=False)
        self.way_ends = (way[0][0], way[-1][0])

    def travel(self, t):
        return float(self.way(min(max(t, self.way_ends[0]), self.way_ends[1])))

    def at(self, t):
        """The channels at {t}: the hips a little ahead of the hands, the blade a little behind, as weight moves."""
        free = self.lead * smooth(t, 0, 0.08) * (1 - smooth(t, self.seconds - 0.12, self.seconds))
        out = {}
        for group, shift in ((HIPS, 0.022), (HEAD, 0.03), (BLADE, -0.012), (FREE, -0.025)):
            row = self.curve(min(max(t + shift * free, self.first), self.last))
            for channel in group:
                out[channel] = float(row[CHANNELS.index(channel)])
        row = self.curve(min(max(t, self.first), self.last))
        for i, channel in enumerate(CHANNELS):
            out.setdefault(channel, float(row[i]))
        if self.shake:
            self.shake(t, out)
        return out

    def planted(self, side, t):
        """1 while a foot stands, 0 in the middle of a step: how far the hips have to stay where it reaches."""
        for step in self.steps:
            if step.foot == side and step.start < t < step.end:
                return 1 - smooth(min(t - step.start, step.end - t), 0, 0.05)
        return 1.0

    def foot(self, side, t):
        """(x, z, yaw, lift) of a foot, on the ground the take started over."""
        x, z, yaw = self.feet[side]
        lift = 0.0
        for step in self.steps:
            if step.foot != side or t <= step.start:
                continue
            u = smooth(t, step.start, step.end)
            if step.carried and t < step.end:
                here, end = z - self.travel(step.start), step.z - self.travel(step.end)
                z = self.travel(t) + here + (end - here) * u
            else:
                z += (step.z - z) * u
            x, yaw = x + (step.x - x) * u, yaw + (step.yaw - yaw) * u
            if t < step.end:
                lift = step.high * math.sin(math.pi * (t - step.start) / (step.end - step.start))
        return x, z, yaw, lift


class Rig:
    """The player's bones, with the blade's bone under the right grip. {frame} poses them all."""

    def __init__(self, names, parents, rest_t, rest_r):
        self.names, self.parents, self.rest_t = names, parents, np.array(rest_t, float)
        self.rest_r = Rotation.from_quat(rest_r).as_matrix()
        self.index = {name: i for i, name in enumerate(names)}
        self.sinks = {}

    def stance(self, take, t, c, hips, spin, ahead):
        """Each ankle's place and foot's turn, the hips' place, and how far below it the feet that stand hold them."""
        pelvis = np.array([0, c['hy'], 0]) + spin @ np.array([c['hx'], 0, c['hz']])
        ankles, held = {}, 0.0
        for side in 'lr':
            x, z, yaw, lift = take.foot(side, t)
            place, facing = spin @ np.array([x, 0, z - ahead]), ry(c['spin'] + yaw)
            joint = hips @ self.rest_t[self.index['upper_leg_' + side]]
            reach = UPPER_LEG + LOWER_LEG - 0.004
            heel = 0.0
            for heel in np.arange(0, 56, 1.0):
                # up on its toes as far as it takes to reach
                ankle = place + np.array([0, lift, 0]) + facing @ (np.array([0, 0, TOE]) + rx(heel) @ np.array([0, ANKLE, -TOE]))
                if np.linalg.norm(ankle - pelvis - joint) <= reach:
                    break
            ankles[side] = (ankle, facing @ rx(heel))
            flat = np.linalg.norm((ankle - pelvis - joint)[[0, 2]])
            most = math.sqrt(max(0.01, reach ** 2 - flat ** 2)) + ankle[1] - joint[1]
            held = max(held, (pelvis[1] - most) * take.planted(side, t))
        return ankles, pelvis, held

    def sunk(self, take, t):
        """How far the hips are let down for the feet to reach, going down for it before it is needed and up after."""
        if take not in self.sinks:
            at = np.arange(0, take.seconds + 1 / 120, 1 / 120)
            held = []
            for each in at:
                c = take.at(each)
                held.append(self.stance(take, each, c, ry(c['spin']) @ turned(c['hyaw'], c['hlean'], c['hbank']),
                                        ry(c['spin']), take.travel(each))[2])
            wide = np.arange(-18, 19)
            bump = 0.5 + 0.5 * np.cos(np.pi * wide / 19)
            held = np.pad(held, 18, mode='wrap' if take.loop else 'edge')
            self.sinks[take] = (at, np.array([(held[i:i + 37] * bump).max() for i in range(len(at))]))
        return float(np.interp(t, *self.sinks[take]))

    def frame(self, take, t):
        """World places and turns of every bone, the root at the origin, and how far ahead the root is."""
        c = take.at(t)
        ahead = take.travel(t)
        n = len(self.names)
        at, turn = np.zeros((n, 3)), np.tile(np.eye(3), (n, 1, 1))
        done = np.zeros(n, bool)

        def put(name, rotation):
            i = self.index[name]
            p = self.parents[i]
            at[i] = at[p] + turn[p] @ self.rest_t[i]
            turn[i] = rotation
            done[i] = True
            return at[i]

        def rests(name):
            i = self.index[name]
            return put(name, turn[self.parents[i]] @ self.rest_r[i])

        spin = ry(c['spin'])
        done[self.index['root']] = True
        hips = spin @ turned(c['hyaw'], c['hlean'], c['hbank'])
        chest = spin @ turned(c['cyaw'], c['clean'], c['cbank'])

        ankles, pelvis, _ = self.stance(take, t, c, hips, spin, ahead)
        pelvis[1] -= self.sunk(take, t)
        at[self.index['hips']], turn[self.index['hips']] = pelvis, hips
        done[self.index['hips']] = True

        put('spine', between(hips, chest, 0.5))
        put('chest', chest)
        look = spin @ turned(c['lyaw'], c['lpitch'], 0)
        toward = Rotation.from_matrix(look @ chest.T).as_rotvec()
        angle = np.linalg.norm(toward)
        if angle > math.radians(75):
            look = Rotation.from_rotvec(toward * math.radians(75) / angle).as_matrix() @ chest
        put('neck', between(chest, look, 0.4))
        put('head', look)

        # ---- legs
        for side in 'lr':
            sign = 1 if side == 'l' else -1
            hip_joint = put('upper_leg_' + side, np.eye(3))
            ankle, foot = ankles[side]
            pole = unit(foot @ Z * 0.75 + hips @ Z * 0.5 + hips @ X * sign * 0.28)
            knee, end = two_bones(hip_joint, ankle, UPPER_LEG, LOWER_LEG, pole)
            turn[self.index['upper_leg_' + side]] = bone_along(unit(knee - hip_joint), pole)
            put('lower_leg_' + side, bone_along(unit(end - knee), pole))
            put('foot_' + side, foot)

        # ---- the blade: the fist around the chest, the blade out of it
        def around(angle_, out_, high_):
            a = math.radians(angle_)
            middle = at[self.index['chest']]
            return np.array([middle[0], 0, middle[2]]) + spin @ np.array([out_ * math.sin(a), 0, out_ * math.cos(a)]) + Y * high_

        def blade(el):
            az, e = math.radians(c['az']), math.radians(el)
            along = np.array([math.cos(e) * math.sin(az), math.sin(e), math.cos(e) * math.cos(az)])
            left = np.array([math.cos(az), 0, -math.sin(az)])
            up = np.array([-math.sin(e) * math.sin(az), math.cos(e), -math.sin(e) * math.cos(az)])
            edge = math.radians(c['edge'])
            faces = math.cos(edge) * left + math.sin(edge) * up
            return spin @ np.column_stack([np.cross(along, -faces), along, -faces])

        fist = around(c['ha'], c['hr'], c['hh'])
        el = c['el']
        held = blade(el)
        two = c['two']
        shoulders = {}
        for _ in range(3):
            second = fist - held[:, 1] * SECOND_HAND
            loose = around(c['fa'], c['fr'], c['fh'])
            goals = {'r': fist, 'l': loose + (second - loose) * two}
            for side in 'lr':
                sign = 1 if side == 'l' else -1
                # the shoulder goes with the hand: ahead as it reaches across, up as it reaches high
                toward = chest.T @ (goals[side] - at[self.index['chest']])
                fore = -sign * min(34, max(-22, 60 * (toward[2] - 0.12) - 26 * sign * (toward[0] - sign * 0.12)))
                rise = sign * min(24, max(-8, 34 * (toward[1] - 0.30)))
                put('shoulder_' + side, chest @ ry(fore) @ rz(rise))
                shoulders[side] = put('upper_arm_' + side, np.eye(3))
            # both hands on it: the pair is drawn in to where both arms reach
            for side, offset in (('r', np.zeros(3)), ('l', -held[:, 1] * SECOND_HAND)):
                if side == 'l' and two < 0.5:
                    continue
                reach = UPPER_ARM + FOREARM - 0.012
                off = fist + offset - shoulders[side]
                far = np.linalg.norm(off)
                if far > reach:
                    fist = fist - unit(off) * (far - reach)
            # the tip stays out of the ground
            for _ in range(6):
                low = fist[1] + (OUTLINE @ held[1]).min()
                if low >= 0.015 or el < -60:
                    break
                el += math.degrees((0.018 - low) / TIP)
                held = blade(el)
        second = fist - held[:, 1] * SECOND_HAND
        loose = around(c['fa'], c['fr'], c['fh'])
        for side, goal in (('r', fist), ('l', loose + (second - loose) * two)):
            sign = 1 if side == 'l' else -1
            pole = chest @ unit(np.array([sign * 0.8, -0.75, -0.45]))
            elbow, end = two_bones(shoulders[side], goal, UPPER_ARM, FOREARM, pole)
            arm = unit(elbow - shoulders[side])
            fore = unit(end - elbow)
            front = np.cross(arm, fore)
            face = chest @ Z if np.linalg.norm(front) < 0.02 else unit(np.cross(unit(front), arm))
            face = chest @ Z * 0.6 + face
            turn[self.index['upper_arm_' + side]] = bone_along(arm, face)
            put('lower_arm_' + side, bone_along(fore, face))
            put('hand_' + side, turn[self.index['lower_arm_' + side]])
        rests('grip_l')
        grip, bone = self.index['grip_r'], self.index['ZuiJin']
        # the grip is wherever puts the blade's bone, fixed on it, where the fist holds it
        turn[grip] = held @ self.rest_r[bone].T
        at[grip] = fist - turn[grip] @ self.rest_t[bone]
        done[grip] = True
        for i in range(n):
            if not done[i]:
                p = self.parents[i]
                at[i], turn[i] = at[p] + turn[p] @ self.rest_t[i], turn[p] @ self.rest_r[i]
                done[i] = True
        return at, turn, ahead
