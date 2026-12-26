"""Poses the arms as their wielder sees them, for the takes played while looking out of the player's own eyes.

Only the arms are seen then, and the chest they hang from is kept before the eyes whatever the body does
(FirstPersonUpdate.java): a take is keyed on where the fists are in the view and how what they hold is turned across it.
The frame is the art's, the eyes level and looking along +Z: +X to the left, +Y up; blocks and degrees.
"""
import math

import numpy as np
from scipy.interpolate import PchipInterpolator
from scipy.spatial.transform import Rotation

from blade_rig import FOREARM, UPPER_ARM, X, Y, Z, bone_along, two_bones, unit

EYE = np.array([0.0, 1.62, 0.0])
# where the chest is held from the eyes (FirstPersonUpdate.CHEST): below its own place, for the arms to come up into the view
CHEST = np.array([0.0, -0.70, 0.02])
# a limb is not drawn quite straight
REACH = UPPER_ARM + FOREARM - 0.03
ARMS = [name + side for side in ('_l', '_r') for name in ('shoulder', 'upper_arm', 'lower_arm', 'hand', 'grip')]
# of those, the ones a take moves as well as turns
SLID = ('shoulder_l', 'shoulder_r', 'grip_l', 'grip_r')


def pose(base=None, **changes):
    made = dict(base or {})
    made.update(changes)
    return made


class View:
    """keys: (second, pose); a pose is a dict of every one of {channels}. {pose_arms}(rig, places, turns, channels) puts them."""

    def __init__(self, name, seconds, keys, channels, pose_arms, loop=False, shake=None):
        self.name, self.seconds, self.loop, self.shake = name, seconds, loop, shake
        self.channels, self.pose_arms = channels, pose_arms
        times = [key[0] for key in keys]
        assert times == sorted(set(times)) and times[0] == 0 and times[-1] == seconds, name
        self.curve = PchipInterpolator(times, np.array([[key[1][c] for c in channels] for key in keys], float), axis=0)

    def at(self, t):
        out = dict(zip(self.channels, (float(v) for v in self.curve(min(max(t, 0), self.seconds)))))
        if self.shake:
            self.shake(t, out)
        return out


def frame(rig, take, t):
    """World places and turns of every bone, the root at the origin: the arms' as {take} has them, the rest at rest."""
    n = len(rig.names)
    at, turn = np.zeros((n, 3)), np.tile(np.eye(3), (n, 1, 1))
    posed = Arms(rig, at, turn)
    channels = take.at(t)
    posed.put('chest', np.eye(3), EYE + CHEST)
    take.pose_arms(posed, channels)
    chest = rig.index['chest']
    for i in range(n):
        if i not in posed.done and rig.parents[i] >= chest:
            p = rig.parents[i]
            at[i], turn[i] = at[p] + turn[p] @ rig.rest_t[i], turn[p] @ rig.rest_r[i]
    return at, turn


def tracks(rig, take, fps):
    """Each frame's place and turn of the arms' bones in their parents, by (bone, path), as a file has them."""
    frames = round(take.seconds * fps)
    out = {}
    for k in range(frames + 1):
        at, turn = frame(rig, take, take.seconds * k / frames)
        for name in ARMS:
            i = rig.index[name]
            back = turn[rig.parents[i]].T
            q = Rotation.from_matrix(back @ turn[i]).as_quat()
            turns = out.setdefault((name, 'rotation'), [])
            turns.append(-q if turns and turns[-1] @ q < 0 else q)
            place = back @ (at[i] - at[rig.parents[i]])
            if name in SLID:
                out.setdefault((name, 'translation'), []).append(place)
            else:
                assert np.abs(place - rig.rest_t[i]).max() < 1e-6, (take.name, name)
    return {key: [tuple(float(v) for v in value) for value in values] for key, values in out.items()}


class Arms:
    def __init__(self, rig, at, turn):
        self.rig, self.at, self.turn, self.done = rig, at, turn, set()

    def put(self, name, rotation, place=None):
        i = self.rig.index[name]
        p = self.rig.parents[i]
        self.at[i] = self.at[p] + self.turn[p] @ self.rig.rest_t[i] if place is None else place
        self.turn[i] = rotation
        self.done.add(i)
        return self.at[i]

    def reach(self, side, fist, elbow=(0.75, -0.9, -0.2), raised=0.0):
        """The arm out to {fist}, its shoulder slid after one it does not reach, and up beside the head as much as it is
        {raised}, for the arm to come in from the side rather than up across the view: the shoulder is out of it."""
        sign = 1 if side == 'l' else -1
        self.put('shoulder_' + side, np.eye(3))
        self.at[self.rig.index['shoulder_' + side]] += np.array([sign * 0.16, 0.62, -0.05]) * raised
        shoulder = self.put('upper_arm_' + side, np.eye(3))
        far = np.linalg.norm(fist - shoulder)
        if far > REACH:
            slip = unit(fist - shoulder) * (far - REACH)
            self.at[self.rig.index['shoulder_' + side]] += slip
            shoulder = self.put('upper_arm_' + side, np.eye(3))
        out, end = two_bones(shoulder, fist, UPPER_ARM, FOREARM, unit(np.array([sign * elbow[0], elbow[1], elbow[2]])))
        upper, fore = unit(out - shoulder), unit(end - out)
        bend = np.cross(upper, fore)
        face = Z if np.linalg.norm(bend) < 0.02 else unit(np.cross(unit(bend), upper))
        face = Z * 0.6 + face
        self.turn[self.rig.index['upper_arm_' + side]] = bone_along(upper, face)
        self.put('lower_arm_' + side, bone_along(fore, face))
        self.put('hand_' + side, bone_along(fore, face))

    def hold(self, grip, bone, fist, turned):
        """{bone}, fixed on {grip}, held at {fist} and turned so."""
        i = self.rig.index[bone]
        held = turned @ self.rig.rest_r[i].T
        self.put(grip, held, fist - held @ self.rig.rest_t[i])


def pointed(az, el, edge):
    """The turn of a blade's bone, +Y along it and -Z its edge: where it points, {az} to the left of ahead and {el} up, and
    where the edge faces across that: 0 to the left, 90 up, 180 to the right, -90 down."""
    az, el, edge = (math.radians(v) for v in (az, el, edge))
    along = np.array([math.cos(el) * math.sin(az), math.sin(el), math.cos(el) * math.cos(az)])
    left = np.array([math.cos(az), 0, -math.sin(az)])
    up = np.array([-math.sin(el) * math.sin(az), math.cos(el), -math.sin(el) * math.cos(az)])
    faces = math.cos(edge) * left + math.sin(edge) * up
    return np.column_stack([np.cross(along, -faces), along, -faces])
