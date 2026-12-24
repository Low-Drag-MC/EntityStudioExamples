"""The knight's bones and its pose: a horse, from where its body is and where its hooves stand.

Controls: body_p, body_r (all of it), chest_r, rump_r (either half bent from the middle), neck1_r, neck2_r, head_r,
<FL|FR|BL|BR>_p (a fetlock's place in the body's space), <..>_r (its hoof's turn), <BL|BR>_shank_r (a hind shank's turn).
"""
from mathutils import Quaternion, Vector

from kit import aim, euler, solve_limb

FORWARD, BACK, DOWN = Vector((0, -1, 0)), Vector((0, 1, 0)), Vector((0, 0, -1))

FRONT = dict(x=0.19, y=-0.40, top=0.98, knee=(-0.42, 0.55), fetlock=(-0.40, 0.15))
HIND = dict(x=0.20, y=0.40, top=1.08, stifle=(0.30, 0.82), hock=(0.54, 0.50), fetlock=(0.47, 0.15))


class Horse:
    def __init__(self):
        b = {
            'root': ((0, 0, 0), (0, 0, 0.2), None),
            'body': ((0, 0.05, 1.12), (0, 0.05, 1.40), 'root'),
            'chest': ((0, -0.05, 1.12), (0, -0.50, 1.18), 'body'),
            'rump': ((0, 0.12, 1.14), (0, 0.56, 1.16), 'body'),
            'neck1': ((0, -0.46, 1.32), (0, -0.62, 1.66), 'chest'),
            'neck2': ((0, -0.62, 1.66), (0, -0.70, 1.98), 'neck1'),
            'head': ((0, -0.70, 1.98), (0, -1.06, 1.66), 'neck2'),
            'tail1': ((0, 0.60, 1.26), (0, 0.76, 1.12), 'rump'),
            'tail2': ((0, 0.76, 1.12), (0, 0.84, 0.86), 'tail1'),
            'tail3': ((0, 0.84, 0.86), (0, 0.86, 0.52), 'tail2'),
        }
        for side, s in (('.L', 1), ('.R', -1)):
            f, h = FRONT, HIND
            x = s * f['x']
            b['arm' + side] = ((x, f['y'], f['top']), (x, *f['knee']), 'chest')
            b['cannon' + side] = ((x, *f['knee']), (x, *f['fetlock']), 'arm' + side)
            b['hoof' + side] = ((x, *f['fetlock']), (x, f['fetlock'][0] - 0.07, 0.02), 'cannon' + side)
            x = s * h['x']
            b['thigh' + side] = ((x, h['y'], h['top']), (x, *h['stifle']), 'rump')
            b['gaskin' + side] = ((x, *h['stifle']), (x, *h['hock']), 'thigh' + side)
            b['shank' + side] = ((x, *h['hock']), (x, *h['fetlock']), 'gaskin' + side)
            b['pastern' + side] = ((x, *h['fetlock']), (x, h['fetlock'][0] - 0.07, 0.02), 'shank' + side)
            b['flank' + side] = ((s * 0.33, 0.05, 1.10), (s * 0.40, 0.05, 0.84), 'body')
            b['hem' + side] = ((s * 0.40, 0.05, 0.84), (s * 0.43, 0.05, 0.56), 'flank' + side)
        self.bones = b
        self.at = {k: Vector(v[0]) for k, v in b.items()}

    def stance(self, **over):
        still = Quaternion()
        c = {k: still for k in ('body_r', 'chest_r', 'rump_r', 'neck1_r', 'neck2_r', 'head_r', 'FL_r', 'FR_r', 'BL_r', 'BR_r',
                                'BL_shank_r', 'BR_shank_r', 'tail1_r', 'tail2_r')}
        c['body_p'] = Vector()
        for side, s in (('L', 1), ('R', -1)):
            c['F' + side + '_p'] = Vector((s * FRONT['x'], *FRONT['fetlock']))
            c['B' + side + '_p'] = Vector((s * HIND['x'], *HIND['fetlock']))
        for key, value in over.items():
            c[key] = (value if isinstance(value, Quaternion) else euler(*value)) if key.endswith('_r') else Vector(value)
        return c

    def pose(self, c):
        out, world, spot = {}, {'root': Quaternion()}, {'root': Vector()}

        def hang(bone, parent, own, moved=None):
            world[bone] = world[parent] @ own
            spot[bone] = spot[parent] + world[parent] @ (self.at[bone] - self.at[parent] + (moved or Vector()))
            out[bone] = (own, moved)

        def turn_to(bone, parent, wanted):
            hang(bone, parent, world[parent].inverted() @ wanted)

        hang('body', 'root', c['body_r'], c['body_p'])
        hang('chest', 'body', c['chest_r'])
        hang('rump', 'body', c['rump_r'])
        hang('neck1', 'chest', c['neck1_r'])
        hang('neck2', 'neck1', c['neck2_r'])
        hang('head', 'neck2', c['head_r'])
        hang('tail1', 'rump', c['tail1_r'])
        hang('tail2', 'tail1', c['tail2_r'])
        for side in ('L', 'R'):
            s = '.' + side
            # before: shoulder, knee bent forward, fetlock
            arm, knee, fet = self.at['arm' + s], self.at['cannon' + s], self.at['hoof' + s]
            top = spot['chest'] + world['chest'] @ (arm - self.at['chest'])
            ahead = world['chest'] @ FORWARD
            mid, end = solve_limb(top, c['F' + side + '_p'], (knee - arm).length, (fet - knee).length, top + ahead * 3)
            bend = mid - (top + end) / 2
            bend = bend if bend.length > 0.004 else ahead
            turn_to('arm' + s, 'chest', aim(knee - arm, FORWARD, mid - top, bend))
            turn_to('cannon' + s, 'arm' + s, aim(fet - knee, FORWARD, end - mid, bend))
            turn_to('hoof' + s, 'cannon' + s, c['F' + side + '_r'])
            # behind: the shank is turned as told, the two bones over it bend to meet it
            hip, stifle, hock, fet = (self.at[k + s] for k in ('thigh', 'gaskin', 'shank', 'pastern'))
            top = spot['rump'] + world['rump'] @ (hip - self.at['rump'])
            shank = c[f'B{side}_shank_r']
            want = c['B' + side + '_p'] - shank @ (fet - hock)
            ahead = world['rump'] @ FORWARD
            mid, end = solve_limb(top, want, (stifle - hip).length, (hock - stifle).length, top + ahead * 3 + Vector((0, 0, -0.6)))
            bend = mid - (top + end) / 2
            turn_to('thigh' + s, 'rump', aim(stifle - hip, FORWARD, mid - top, bend))
            turn_to('gaskin' + s, 'thigh' + s, aim(hock - stifle, FORWARD, end - mid, bend))
            turn_to('shank' + s, 'gaskin' + s, shank)
            turn_to('pastern' + s, 'shank' + s, c['B' + side + '_r'])
        return out
