"""An upright body: its bones by a few measures, and its pose from controls that say where hands and feet are.

Controls (places in blocks, turns as kit.euler's degrees: lean forward, turn left, roll left):
  hips_p, hips_r            moved from rest, and turned; everything hangs from them
  waist_r, chest_r, neck_r, head_r, clav_L_r, clav_R_r    added to what they hang from
  hand_L_p, hand_R_p        where the fists are, in the chest's space (they go along when the chest turns)
  hand_L_r, hand_R_r        how the fists are turned, in the chest's space. A hanging fist's grip runs forward
  elbow_L_p, elbow_R_p      where the elbows point, in the chest's space
  foot_L_p, foot_R_p        where the ankles are, in the body's space: they stay when the hips move
  foot_L_r, foot_R_r        how the feet are turned
  item_L_r, item_R_r, item_L_p, item_R_p    what a fist holds, from how it holds it at rest
  extra bones               <bone>_r, <bone>_p
"""
from mathutils import Matrix, Quaternion, Vector

from kit import aim, euler, solve_limb

FORWARD, BACK, DOWN = Vector((0, -1, 0)), Vector((0, 1, 0)), Vector((0, 0, -1))


class Human:
    def __init__(self, hip=0.86, hip_x=0.13, knee=0.46, ankle=0.10, waist=1.00, chest=1.18, neck=1.42, head=1.50,
                 top=1.92, shoulder_x=0.29, shoulder=1.36, elbow=1.06, wrist=0.80, fist=0.09, clav=0.10, extra=()):
        self.m = dict(hip=hip, hip_x=hip_x, knee=knee, ankle=ankle, shoulder_x=shoulder_x, shoulder=shoulder,
                      elbow=elbow, wrist=wrist, fist=fist)
        bones = {
            'root': ((0, 0, 0), (0, 0, 0.2), None),
            'hips': ((0, 0, hip), (0, 0, waist), 'root'),
            'waist': ((0, 0, waist), (0, 0, chest), 'hips'),
            'chest': ((0, 0, chest), (0, 0, neck), 'waist'),
            'neck': ((0, 0, neck), (0, 0, head), 'chest'),
            'head': ((0, 0, head), (0, 0, top), 'neck'),
        }
        for side, s in (('.L', 1), ('.R', -1)):
            x = s * shoulder_x
            bones['clav' + side] = ((s * clav, 0, shoulder), (x, 0, shoulder), 'chest')
            bones['uarm' + side] = ((x, 0, shoulder), (x, 0, elbow), 'clav' + side)
            bones['farm' + side] = ((x, 0, elbow), (x, 0, wrist), 'uarm' + side)
            bones['hand' + side] = ((x, 0, wrist), (x, 0, wrist - fist * 1.6), 'farm' + side)
            bones['item' + side] = ((x, 0, wrist - fist), (x, -0.25, wrist - fist), 'hand' + side)
            bones['thigh' + side] = ((s * hip_x, 0, hip), (s * hip_x, 0, knee), 'hips')
            bones['shin' + side] = ((s * hip_x, 0, knee), (s * hip_x, 0, ankle), 'thigh' + side)
            bones['foot' + side] = ((s * hip_x, 0, ankle), (s * hip_x, -0.16, ankle * 0.4), 'shin' + side)
        for name, head_, tail, parent in extra:
            bones[name] = (head_, tail, parent)
        self.bones = bones
        self.extra = [e[0] for e in extra]
        self.at = {name: Vector(b[0]) for name, b in bones.items()}

    def stance(self, **over):
        m = self.m
        still = Quaternion()
        c = {k: still for k in ('hips_r', 'waist_r', 'chest_r', 'neck_r', 'head_r', 'clav_L_r', 'clav_R_r', 'hand_L_r',
                                'hand_R_r', 'foot_L_r', 'foot_R_r', 'item_L_r', 'item_R_r')}
        c.update(hips_p=Vector(), item_L_p=Vector(), item_R_p=Vector(), root_p=Vector(), root_r=still)
        for side, s in (('L', 1), ('R', -1)):
            x = s * m['shoulder_x']
            c[f'hand_{side}_p'] = Vector((x, 0, m['wrist'] - m['fist']))
            c[f'elbow_{side}_p'] = Vector((x + s * 0.35, 0.8, m['elbow'] - 0.3))
            c[f'foot_{side}_p'] = Vector((s * m['hip_x'], 0, m['ankle']))
        for bone in self.extra:
            c[bone + '_r'] = still
            c[bone + '_p'] = Vector()
        for key, value in over.items():
            c[key] = (value if isinstance(value, Quaternion) else euler(*value)) if key.endswith('_r') else Vector(value)
        return c

    def pose(self, c):
        """Controls to each bone's own turn under its parent, in the body's axes, and the places moved."""
        out, world, spot = {}, {'root': c.get('root_r', Quaternion())}, {'root': c.get('root_p', Vector())}
        out['root'] = (world['root'], spot['root'])

        def hang(bone, parent, own, moved=None):
            world[bone] = world[parent] @ own
            spot[bone] = spot[parent] + world[parent] @ (self.at[bone] - self.at[parent] + (moved or Vector()))
            out[bone] = (own, moved)

        def turn_to(bone, parent, wanted, moved=None):
            hang(bone, parent, world[parent].inverted() @ wanted, moved)

        hang('hips', 'root', c['hips_r'], c['hips_p'])
        hang('waist', 'hips', c['waist_r'])
        hang('chest', 'waist', c['chest_r'])
        hang('neck', 'chest', c['neck_r'])
        hang('head', 'neck', c['head_r'])
        m = self.m
        for side in ('L', 'R'):
            hang('clav.' + side, 'chest', c[f'clav_{side}_r'])
            of_chest = lambda p: spot['chest'] + world['chest'] @ (p - self.at['chest'])
            fist = world['chest'] @ c[f'hand_{side}_r']
            wrist = of_chest(c[f'hand_{side}_p']) - fist @ (DOWN * m['fist'])
            pole = of_chest(c[f'elbow_{side}_p'])
            upper, lower = m['shoulder'] - m['elbow'], m['elbow'] - m['wrist']
            top = spot['clav.' + side] + world['clav.' + side] @ (self.at['uarm.' + side] - self.at['clav.' + side])
            elbow, wrist = solve_limb(top, wrist, upper, lower, pole)
            bend = elbow - (top + wrist) / 2
            if bend.length < 1e-4:
                bend = pole - top
            turn_to('uarm.' + side, 'clav.' + side, aim(DOWN, BACK, elbow - top, bend))
            turn_to('farm.' + side, 'uarm.' + side, aim(DOWN, BACK, wrist - elbow, bend))
            turn_to('hand.' + side, 'farm.' + side, fist)
            hang('item.' + side, 'hand.' + side, c[f'item_{side}_r'], c[f'item_{side}_p'])

            top = spot['hips'] + world['hips'] @ (self.at['thigh.' + side] - self.at['hips'])
            foot = world['root'] @ c[f'foot_{side}_r']
            ankle = spot['root'] + world['root'] @ c[f'foot_{side}_p']
            toes = foot @ FORWARD
            knee_to = c.get(f'knee_{side}_p')
            pole = top + Vector((toes.x, toes.y, 0)) * 3 + Vector((0.25 if side == 'L' else -0.25, 0, 0)) \
                if knee_to is None else spot['root'] + world['root'] @ knee_to
            knee, ankle = solve_limb(top, ankle, m['hip'] - m['knee'], m['knee'] - m['ankle'], pole)
            bend = knee - (top + ankle) / 2
            if bend.length < 1e-4:
                bend = toes
            turn_to('thigh.' + side, 'hips', aim(DOWN, FORWARD, knee - top, bend))
            turn_to('shin.' + side, 'thigh.' + side, aim(DOWN, FORWARD, ankle - knee, bend))
            turn_to('foot.' + side, 'shin.' + side, foot)
        for bone in self.extra:
            hang(bone, self.bones[bone][2], c[bone + '_r'], c[bone + '_p'])
        return out


class Crew:
    """Several bodies and loose bones in one: each body's bones and controls go by a prefix of its own.

    bodies: prefix -> (Human, where it stands, what its root hangs from); extra as a Human's."""

    def __init__(self, bodies, extra):
        self.bodies, self.extra = bodies, [e[0] for e in extra]
        self.bones = {'root': ((0, 0, 0), (0, 0, 0.2), None)}
        for name, head, tail, parent in extra:
            self.bones[name] = (head, tail, parent)
        for prefix, (body, at, hung) in bodies.items():
            at = Vector(at)
            for name, (head, tail, parent) in body.bones.items():
                self.bones[prefix + name] = (Vector(head) + at, Vector(tail) + at, prefix + parent if parent else hung)

    def stance(self, **over):
        still = Quaternion()
        c = {'root_r': still, 'root_p': Vector()}
        for bone in self.extra:
            c[bone + '_r'], c[bone + '_p'] = still, Vector()
        for prefix, (body, _, _) in self.bodies.items():
            c.update({prefix + k: v for k, v in body.stance().items()})
        for key, value in over.items():
            c[key] = (value if isinstance(value, Quaternion) else euler(*value)) if key.endswith('_r') else Vector(value)
        return c

    def pose(self, c):
        out = {'root': (c['root_r'], c['root_p'])}
        for bone in self.extra:
            out[bone] = (c[bone + '_r'], c[bone + '_p'])
        for prefix, (body, _, _) in self.bodies.items():
            own = {k[len(prefix):]: v for k, v in c.items() if k.startswith(prefix)}
            out.update({prefix + bone: turned for bone, turned in body.pose(own).items()})
        return out


class Placed:
    """Parts of one body of a crew: built where a body stands alone, then put in its place."""

    def __init__(self, parts, prefix, at):
        self.parts, self.prefix, self.at = parts, prefix, Vector(at)
        self.rng = parts.rng

    def add(self, *args, **more):
        have = len(self.parts.objects)
        self.parts.add(*args, **more)
        for obj in self.parts.objects[have:]:
            obj.data.transform(Matrix.Translation(self.at))
            for group in obj.vertex_groups:
                group.name = self.prefix + group.name
        return self
