"""Moves the pieces have in common: marching, breathing, and the poses they are made of."""
import math

from mathutils import Quaternion, Vector

from kit import Clip, euler


def ease(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def add(controls, name, value):
    if name.endswith('_r'):
        turn = value if isinstance(value, Quaternion) else euler(*value)
        controls[name] = turn @ controls.get(name, Quaternion())
    else:
        controls[name] = controls.get(name, Vector()) + Vector(value)


def breathing(seconds, deep=1.0):
    """Goes round once in the clip, so the clip loops."""
    def layer(t, c):
        a = 2 * math.pi * t / seconds
        add(c, 'chest_r', (-1.6 * deep * math.sin(a), 0, 0))
        add(c, 'hips_p', (0.004 * math.sin(a / 1 + 1.0), 0, -0.006 * deep * (1 - math.cos(a)) / 2))
        add(c, 'head_r', (1.2 * deep * math.sin(a - 0.6), 0, 0))
        for side, s in (('L', 1), ('R', -1)):
            add(c, f'clav_{side}_r', (0, 0, -s * 1.3 * deep * math.sin(a - 0.3)))
            add(c, f'hand_{side}_p', (0, 0, 0.006 * deep * math.sin(a - 0.5)))
    return layer


def gait(body, seconds, stride, lift=0.14, bob=0.035, sway=0.02, lean=4.0, twist=8.0, swing=0.0, duty=0.62, width=1.0,
         tilt=2.5):
    """Two steps in the clip. stride is the ground covered by both, the speed it is played at is stride / seconds."""
    m = body.m
    ground = stride * duty

    def layer(t, c):
        for side, s, offset in (('L', 1, 0.0), ('R', -1, 0.5)):
            p = (t / seconds + offset) % 1.0
            if p < duty:
                u = p / duty
                y, z = ground * (u - 0.5), 0.0
                # heel first, then flat, then off the toes
                pitch = -16 * (1 - ease(u / 0.18)) + 30 * ease((u - 0.72) / 0.28)
                z = 0.045 * ease((u - 0.72) / 0.28)
            else:
                u = (p - duty) / (1 - duty)
                y = ground * (0.5 - ease(u))
                z = lift * math.sin(math.pi * u) ** 0.9 + 0.045 * (1 - ease(u / 0.4))
                pitch = 30 * (1 - ease(u / 0.55)) - 16 * ease((u - 0.4) / 0.6)
            c[f'foot_{side}_p'] = Vector((s * m['hip_x'] * width, y, m['ankle'] + z))
            c[f'foot_{side}_r'] = euler(pitch, s * 5)
        a = 2 * math.pi * t / seconds
        # lowest as a foot takes the weight, highest over it
        add(c, 'hips_p', (sway * math.sin(a), 0, -bob * (1 + math.cos(2 * a - 0.7)) - 0.012))
        add(c, 'hips_r', (lean * 0.35, -twist * 0.55 * math.cos(a), -tilt * math.sin(a)))
        add(c, 'waist_r', (lean * 0.3, twist * 0.4 * math.cos(a), tilt * 0.6 * math.sin(a)))
        add(c, 'chest_r', (lean * 0.35 + 1.5 * math.cos(2 * a), twist * 0.7 * math.cos(a), tilt * 0.6 * math.sin(a)))
        add(c, 'head_r', (-lean * 0.7 - 1.5 * math.cos(2 * a - 0.4), -twist * 0.5 * math.cos(a), 0))
        if swing:
            add(c, 'hand_L_p', (0, swing * math.cos(a), 0.3 * swing * abs(math.cos(a))))
            add(c, 'hand_R_p', (0, -swing * math.cos(a), 0.3 * swing * abs(math.cos(a))))
    return layer


def steady(name, seconds, *layers):
    clip = Clip(name, seconds, loop=True)
    for layer in layers:
        clip.layer(layer)
    return clip
