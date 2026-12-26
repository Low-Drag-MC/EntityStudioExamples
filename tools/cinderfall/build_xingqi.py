"""Builds the bow XingQi, its arrow and its takes for the Cinderfall example from the art's in-place files.

python tools/cinderfall/build_xingqi.py <map/Cinderfall/Player> <es/sources folder>

Writes xingqi.glb, the player's skeleton with the bow's bones under grip_l, the bow's mesh, an arrow on its string and
the takes the example plays; and stellar.glb, the arrow alone, its tip at the origin and pointing along +Z, for one that
has been let go.

As with the blade (build_zuijin.py) the takes are played by the body's blueprint, which only has es:player's bones, and
the bow's rig follows the body. So:

  * the bow's own turn in the hand (its bone XingQi) moves to grip_l, an es:player bone the body's own takes leave at
    rest. XingQi rests at the angle it has standing in xq_idle.
  * its limbs, its string and what hangs off it are not kept: every take bends the limbs by one number and moves the
    string straight back by another, which the bow's own blueprint does from curves. The one track kept for that is
    StringCenter's place in the takes that draw or loose, which the example's generator reads the curves off
    (BowMoveAssets).

Drawing and loosing are played from the spine up over whatever the legs do. The takes turn the hips, each its own way,
and bend the back to make up for it; over the hips of another the bow would point elsewhere. So in every take the hips'
turn is folded into what hangs from them, the spine and the legs: the pose is the same, the hips stand straight, and the
upper body of one take over the legs of another still aims where it did.

Its steps are not used (dev/BowSteps.java): of its runs one is kept, for how the arm carries the bow.

The art's takes are in place. Those that go somewhere get their travel back on the root bone, read off the art's own
preview file, to be played as movement.

Not the art's are the takes the wielder sees out of their own eyes (xingqi_view.py): the arms alone, made to have the
string where the art's have it.

Nor is how far the bow leans in the dodges. Standing and running its top leans to the wielder's
left; the dodges ahead, to the right and between threw it over to the right and back, most of half a turn within a few
frames, which read as the bow tumbling. And the turn on the grip then came near half a turn from the one it is carried
with, where a blend between the two goes through either side: it flipped within a frame as a dodge ended. So the bow is
kept leaning about as it is carried, held where it was and pointing the same way.
"""
import math, os, struct, sys

import first_person, xingqi_view
from blade_rig import Rig

from build_zuijin import (FLOAT, Builder, add, angle_deg, compose, inverse, mat_apply, matrix, node_index, parents,
                          qconj, qmul, qnormalize, qrot, read_accessor, read_glb, rest, sub, subtree, world, write_glb)

FPS = 60
GRIP, BOW, STRING, ARROW, HOLD_CLIP = 'grip_l', 'XingQi', 'StringCenter', 'Stellar', 'xq_idle'
# in the bow's space its arrow flies along +Z; the arrow's model points along +Y, its middle at its origin
ARROW_HALF = 0.52
ARROW_ON_STRING = ((0.0, 0.0, ARROW_HALF), (math.sqrt(0.5), 0.0, 0.0, math.sqrt(0.5)))

WAYS = ('f', 'fr', 'r', 'br', 'b', 'bl', 'l', 'fl')
MOTION, PREVIEW = 'XingQi_Motion03/XingQi_Overlay.glb', 'XingQi_Motion03/XingQi_Player.glb'
HUNT, SKYFALL = 'XingQi_Hunt02/Hunt_Overlay.glb', 'XingQi_Ultimate08/Skyfall_Overlay.glb'


def eight(name):
    return ['%s_%s' % (name, way) for way in WAYS]


# loops keep every other frame: they are slow
STANCE_LOOPS = ['xq_idle', 'xq_ready', 'xq_air', 'xq_run_f']
LOOPS = STANCE_LOOPS + ['xq_hold_full']
STANCE_WHOLE = ['xq_land']
WHOLE = STANCE_WHOLE + ['xq_counter', 'xq_quick_1', 'xq_quick_2', 'xq_quick_3', 'xq_draw_full', 'xq_release_half',
                        'xq_release_full', 'xq_equip']
TRAVELLING = eight('xq_dash') + eight('xq_phase')
# played by the wielder's own body, which has no string
STANCES = set(STANCE_LOOPS + STANCE_WHOLE)
HANGS_FROM_HIPS = ('spine', 'upper_leg_l', 'upper_leg_r')
# how far to the wielder's left the bow leans at least in the dodges, about as it is carried, and how much they keep of
# going past that
LEAST_LEAN, LEAN = math.radians(55), 0.1


class Source:
    """A file of the art's: its nodes' rests and its takes as lists of values by (bone, path)."""

    def __init__(self, path):
        self.path = path
        self.gltf, self.binary = read_glb(path)
        self.names = [n.get('name') for n in self.gltf['nodes']]
        self.anims = {a['name']: a for a in self.gltf.get('animations', [])}

    def take(self, name):
        anim, found, count = self.anims[name], {}, None
        for channel in anim['channels']:
            sampler = anim['samplers'][channel['sampler']]
            assert sampler.get('interpolation', 'LINEAR') == 'LINEAR'
            times = [t[0] for t in read_accessor(self.gltf, self.binary, sampler['input'])]
            values = read_accessor(self.gltf, self.binary, sampler['output'])
            count = len(values) if count is None else count
            assert len(values) == count and abs(times[-1] - (count - 1) / FPS) < 1e-3, name
            found[(self.names[channel['target']['node']], channel['target']['path'])] = values
        return found, count


def strings_of(take, step):
    """Where a take has the string along the bow's way, a value a frame."""
    kept = [place[2] for place in take.get((STRING, 'translation'), [])]
    whole = []
    for a, b in zip(kept, kept[1:]):
        whole += [a + (b - a) * k / step for k in range(step)]
    return whole + kept[-1:]


def continuous(turns):
    out = []
    for q in turns:
        q = qnormalize(q)
        out.append(tuple(-c for c in q) if out and sum(a * b for a, b in zip(q, out[-1])) < 0 else q)
    return out


def rebuilt(take, count, rests, hold, bow_bones):
    """The take with the hips straight, the bow's turn on the grip and none of the bow's own bones but the string's
    place."""
    out = {key: list(values) for key, values in take.items() if key[0] not in bow_bones}
    out[(STRING, 'translation')] = list(take[(STRING, 'translation')])
    grip_rest, bow_rest = rests[GRIP], rests[BOW]
    places, turns = [], []
    for turn in take[(BOW, 'rotation')]:
        relative = qmul(qnormalize(turn), qconj(hold))
        place, q = compose(grip_rest, (sub(bow_rest[0], qrot(relative, bow_rest[0])), relative))
        places.append(place)
        turns.append(q)
    out[(GRIP, 'translation')], out[(GRIP, 'rotation')] = places, continuous(turns)
    hips = [qnormalize(q) for q in out.pop(('hips', 'rotation'))]
    for bone in HANGS_FROM_HIPS:
        place, turn = (out.get((bone, path), [still] * count)
                       for path, still in zip(('translation', 'rotation'), rests[bone]))
        out[(bone, 'translation')] = [qrot(h, p) for h, p in zip(hips, place)]
        out[(bone, 'rotation')] = continuous(qmul(h, qnormalize(q)) for h, q in zip(hips, turn))
    return out


def placed(parent, rests, take, k, bone, still):
    """Where `bone` is, and how turned, at the take's k-th value."""
    out = None
    while bone is not None:
        t, q = still.get(bone, rests[bone])
        t = take.get((bone, 'translation'), [t] * (k + 1))[k]
        q = take.get((bone, 'rotation'), [q] * (k + 1))[k]
        local = (tuple(t), qnormalize(q))
        out = local if out is None else compose(local, out)
        bone = parent[bone]
    return out


def parent_names(source):
    above = parents(source.gltf)
    return {name: source.names[above[i]] if i in above else None for i, name in enumerate(source.names)}


def less_lean(take, count, parent, rests, hold):
    """The bow turned on the grip about its own way ahead, for its top to stay to the wielder's left."""
    bow = (rests[BOW][0], hold)
    places, turns = [], []
    for k in range(count):
        turn = placed(parent, rests, take, k, BOW, {BOW: bow})[1]
        x, y, z = qrot(turn, (0, 1, 0))
        ahead = qrot(turn, (0, 0, 1))
        # level, to the wielder's left, and what is up of it across the bow's way
        left = (ahead[2], 0.0, -ahead[0])
        upright = (ahead[1] * left[2], ahead[2] * left[0] - ahead[0] * left[2], -ahead[1] * left[0])
        lean = math.atan2(x * left[0] + z * left[2], x * upright[0] + y * upright[1] + z * upright[2])
        back = min(0.0, (lean - LEAST_LEAN) * (1 - LEAN)) / 2
        rolled = (bow[0], qmul(hold, (0.0, 0.0, math.sin(back), math.cos(back))))
        place, q = compose((take[(GRIP, 'translation')][k], take[(GRIP, 'rotation')][k]), compose(rolled, inverse(bow)))
        places.append(place)
        turns.append(q)
    take[(GRIP, 'translation')], take[(GRIP, 'rotation')] = places, continuous(turns)


def thinned(take, count):
    assert count % 2 == 1
    return {key: values[::2] for key, values in take.items()}


def steady(values, still):
    return all(max(abs(a - b) for a, b in zip(v, still)) < 1e-6 for v in values)


def build(art, target):
    motion = Source(os.path.join(art, MOTION))
    preview = Source(os.path.join(art, PREVIEW))
    gltf, binary = motion.gltf, motion.binary
    bow, string = node_index(gltf, BOW), node_index(gltf, STRING)
    rests = {motion.names[i]: rest(n) for i, n in enumerate(gltf['nodes'])}
    bow_bones = {motion.names[i] for i in subtree(gltf, bow)}
    hold = qnormalize(motion.take(HOLD_CLIP)[0][(BOW, 'rotation')][0])

    takes = {}

    assert {motion.names[c] for c in gltf['nodes'][node_index(gltf, 'hips')]['children']} == set(HANGS_FROM_HIPS)
    assert rests['hips'][1] == (0, 0, 0, 1)

    def put(source, name, kind):
        take, count = source.take(name)
        made = rebuilt(take, count, rests, hold, bow_bones)
        if name in STANCES:
            del made[(STRING, 'translation')]
        step = 1
        if kind == 'loop':
            made, step = thinned(made, count), 2
        if kind == 'travel':
            way = preview.take(name)[0][('root', 'translation')]
            assert len(way) == count
            less_lean(made, count, parent_names(motion), rests, hold)
            made[('root', 'translation')] = [(x - way[0][0], 0.0, z - way[0][2]) for x, _, z in way]
        takes[name] = (made, step)

    for name in LOOPS:
        put(motion, name, 'loop')
    for name in WHOLE:
        put(motion, name, 'whole')
    for name in TRAVELLING:
        put(motion, name, 'travel')
    hunt = Source(os.path.join(art, HUNT))
    put(hunt, 'xq_hunt_draw', 'whole')
    put(hunt, 'xq_hunt_release', 'whole')
    put(Source(os.path.join(art, SKYFALL)), 'xq_skyfall', 'whole')
    above = parents(gltf)
    rig = Rig(motion.names, [above.get(i, -1) for i in range(len(motion.names))],
              [rests[name][0] for name in motion.names], [hold if name == BOW else rests[name][1] for name in motion.names])
    for take in xingqi_view.takes({name: strings_of(*take) for name, take in takes.items()}):
        takes[take.name] = (first_person.tracks(rig, take, FPS), 1)

    # ---- the model: the bow bound at its new rest, and the arrow on a bone of its own on the string
    parent_of = parents(gltf)
    old = [rest(n) for n in gltf['nodes']]
    new = list(old)
    new[bow] = (old[bow][0], hold)
    move = compose(world(gltf, parent_of, new, bow), inverse(world(gltf, parent_of, old, bow)))
    out = Builder(gltf, binary)
    assert len(gltf['skins']) == 1
    skin = gltf['skins'][0]
    joints = subtree(gltf, bow)
    for i, joint in enumerate(skin['joints']):
        ibm = read_accessor(gltf, binary, skin['inverseBindMatrices'])[i]
        expected = matrix(inverse(world(gltf, parent_of, old, joint)))
        assert max(abs(a - b) for a, b in zip(ibm, expected)) < 1e-4, motion.names[joint]
    gltf['nodes'][bow]['rotation'] = list(hold)

    arrow = len(gltf['nodes'])
    gltf['nodes'].append({'name': ARROW, 'translation': list(ARROW_ON_STRING[0]), 'rotation': list(ARROW_ON_STRING[1])})
    gltf['nodes'][string].setdefault('children', []).append(arrow)
    parent_of[arrow] = string
    new.append(ARROW_ON_STRING)
    skin['joints'].append(arrow)
    skin['inverseBindMatrices'] = out.floats(
        [matrix(inverse(world(gltf, parent_of, new, joint))) for joint in skin['joints']], 'MAT4')

    mesh = next(n for n in gltf['nodes'] if 'mesh' in n)
    for primitive in gltf['meshes'][mesh['mesh']]['primitives']:
        attributes = primitive['attributes']
        for js, ws in zip(read_accessor(gltf, binary, attributes['JOINTS_0']),
                          read_accessor(gltf, binary, attributes['WEIGHTS_0'])):
            assert all(w == 0 or skin['joints'][j] in joints for j, w in zip(js, ws)), 'a bow vertex on a body bone'
        attributes['POSITION'] = out.floats(
            [add(move[0], qrot(move[1], p)) for p in read_accessor(gltf, binary, attributes['POSITION'])],
            'VEC3', bounds=True, target=34962)
        attributes['NORMAL'] = out.floats(
            [qrot(move[1], n) for n in read_accessor(gltf, binary, attributes['NORMAL'])], 'VEC3', target=34962)

    stellar = arrow_of(os.path.join(art, 'Relics_02/Stellar_ES.glb'), gltf, binary)
    place = world(gltf, parent_of, new, arrow)
    slot = len(skin['joints']) - 1
    primitive = {
        'attributes': {
            'POSITION': out.floats([add(place[0], qrot(place[1], p)) for p in stellar['positions']],
                                   'VEC3', bounds=True, target=34962),
            'NORMAL': out.floats([qrot(place[1], n) for n in stellar['normals']], 'VEC3', target=34962),
            'TEXCOORD_0': out.floats(stellar['uvs'], 'VEC2', target=34962),
            'JOINTS_0': ints(out, [(slot, 0, 0, 0)] * len(stellar['positions']), 'VEC4', 5121, 34962),
            'WEIGHTS_0': out.floats([(1.0, 0.0, 0.0, 0.0)] * len(stellar['positions']), 'VEC4', target=34962)},
        'indices': ints(out, [(i,) for i in stellar['indices']], 'SCALAR', 5123, 34963),
        'material': gltf['meshes'][mesh['mesh']]['primitives'][0]['material']}
    gltf['meshes'].append({'name': 'Stellar_Geo', 'primitives': [primitive]})
    gltf['nodes'].append({'name': 'Stellar_Geo', 'mesh': len(gltf['meshes']) - 1, 'skin': 0})
    gltf['scenes'][gltf.get('scene', 0)]['nodes'].append(len(gltf['nodes']) - 1)

    # ---- the takes
    index = {n.get('name'): i for i, n in enumerate(gltf['nodes'])}
    clocks = {}
    gltf['animations'] = []
    for name, (take, step) in takes.items():
        count = len(next(iter(take.values())))
        clock = clocks.setdefault((count, step), out.floats([(k * step / FPS,) for k in range(count)], 'SCALAR', True))
        anim = {'name': name, 'samplers': [], 'channels': []}
        for (bone, path), values in take.items():
            still = rests[bone][0 if path == 'translation' else 1]
            if steady(values, still):
                continue
            anim['channels'].append({'sampler': len(anim['samplers']), 'target': {'node': index[bone], 'path': path}})
            anim['samplers'].append({'input': clock, 'interpolation': 'LINEAR', 'output': out.floats(
                values, 'VEC3' if path == 'translation' else 'VEC4')})
        gltf['animations'].append(anim)
    pack(gltf, out, os.path.join(target, 'xingqi.glb'))
    alone(stellar, motion, os.path.join(target, 'stellar.glb'))
    print('%d takes; the bow rests %.1f deg from the art\'s bind' % (len(takes), angle_deg(qmul(hold, qconj(old[bow][1])))))
    check(Source(motion.path), takes, rests, hold)


def ints(out, rows, kind, component, target):
    """Integer data beside Builder.floats, packed the same way."""
    fmt = {5121: 'B', 5123: 'H'}[component]
    accessor = {'componentType': component, 'type': kind, 'count': len(rows)}
    out.pending.append((accessor, b''.join(struct.pack('<%d%s' % (len(r), fmt), *r) for r in rows), target))
    return -len(out.pending)


def arrow_of(path, bow_gltf, bow_binary):
    """The arrow's mesh in its own bone's space; it wears the bow's material, whose pictures are the same."""
    gltf, binary = read_glb(path)

    def picture(g, b, i):
        view = g['bufferViews'][g['images'][i]['bufferView']]
        return b[view.get('byteOffset', 0):view.get('byteOffset', 0) + view['byteLength']]

    same = all(picture(gltf, binary, i) == picture(bow_gltf, bow_binary, i) for i in range(len(gltf['images'])))
    assert same, 'the arrow has pictures of its own'
    node = next(n for n in gltf['nodes'] if 'mesh' in n)
    skin = gltf['skins'][node['skin']]
    ibms = read_accessor(gltf, binary, skin['inverseBindMatrices'])
    slot = skin['joints'].index(node_index(gltf, ARROW))
    [primitive] = gltf['meshes'][node['mesh']]['primitives']
    read = lambda name: read_accessor(gltf, binary, primitive['attributes'][name])
    assert all(w == 0 or j == slot for js, ws in zip(read('JOINTS_0'), read('WEIGHTS_0')) for j, w in zip(js, ws))
    positions = [mat_apply(ibms[slot], p) for p in read('POSITION')]
    top = max(p[1] for p in positions)
    assert abs(top - ARROW_HALF) < 0.03, top
    turn = [ibms[slot][c * 4 + r] for c in range(3) for r in range(3)]
    normals = [tuple(sum(turn[c * 3 + r] * n[c] for c in range(3)) for r in range(3)) for n in read('NORMAL')]
    return {'positions': positions, 'normals': normals, 'uvs': read('TEXCOORD_0'), 'top': top,
            'indices': [i[0] for i in read_accessor(gltf, binary, primitive['indices'])]}


def streak(sides=8, rings=((0.0, 0.15), (-0.03, 1.0), (-0.35, 0.8), (-1.0, 0.1))):
    """What an arrow draws behind it: a tube from the origin back along -Z, one long and one thick, to be stretched.
    V runs from its tail at 0 to its head at 1, U round it."""
    positions, normals, uvs, indices = [], [], [], []
    for z, radius in rings:
        for k in range(sides + 1):
            x, y = math.cos(2 * math.pi * k / sides), math.sin(2 * math.pi * k / sides)
            positions.append((x * radius, y * radius, z))
            normals.append((x, y, 0.0))
            uvs.append((k / sides, 1.0 + z))
    for ring in range(len(rings) - 1):
        for k in range(sides):
            a = ring * (sides + 1) + k
            b = a + sides + 1
            indices += [a, a + 1, b, b, a + 1, b + 1]
    return positions, normals, uvs, indices


def alone(stellar, motion, path):
    """The arrow by itself, unskinned: +Y of its own model to +Z, its tip at the origin; and its streak."""
    turn = ARROW_ON_STRING[1]
    source, source_binary = read_glb(motion.path)
    gltf = {'asset': {'version': '2.0'}, 'scene': 0, 'scenes': [{'nodes': [0, 1]}],
            'nodes': [{'name': 'Stellar', 'mesh': 0}, {'name': 'Streak', 'mesh': 1}],
            'materials': source['materials'], 'textures': source['textures'], 'images': source['images'],
            'samplers': source.get('samplers', []), 'accessors': source['accessors'],
            'bufferViews': source['bufferViews'], 'extensionsUsed': source.get('extensionsUsed', [])}
    out = Builder(gltf, source_binary)
    gltf['meshes'] = [{'name': 'Stellar_Geo', 'primitives': [{
        'attributes': {
            'POSITION': out.floats([add((0, 0, -stellar['top']), qrot(turn, p)) for p in stellar['positions']],
                                   'VEC3', bounds=True, target=34962),
            'NORMAL': out.floats([qrot(turn, n) for n in stellar['normals']], 'VEC3', target=34962),
            'TEXCOORD_0': out.floats(stellar['uvs'], 'VEC2', target=34962)},
        'indices': ints(out, [(i,) for i in stellar['indices']], 'SCALAR', 5123, 34963),
        'material': 0}]}]
    positions, normals, uvs, indices = streak()
    gltf['meshes'].append({'name': 'Streak_Geo', 'primitives': [{
        'attributes': {'POSITION': out.floats(positions, 'VEC3', bounds=True, target=34962),
                       'NORMAL': out.floats(normals, 'VEC3', target=34962),
                       'TEXCOORD_0': out.floats(uvs, 'VEC2', target=34962)},
        'indices': ints(out, [(i,) for i in indices], 'SCALAR', 5123, 34963),
        'material': 0}]})
    pack(gltf, out, path)


def pack(gltf, out, path):
    for anim in gltf.get('animations', []):
        for sampler in anim['samplers']:
            sampler['input'], sampler['output'] = out.copy(sampler['input']), out.copy(sampler['output'])
    for mesh in gltf['meshes']:
        for primitive in mesh['primitives']:
            primitive['attributes'] = {key: out.copy(i) for key, i in primitive['attributes'].items()}
            primitive['indices'] = out.copy(primitive['indices'])
    for skin in gltf.get('skins', []):
        skin['inverseBindMatrices'] = out.copy(skin['inverseBindMatrices'])
    for image in gltf.get('images', []):
        image['bufferView'] = out.copy_view(image['bufferView'])
    out.finish()
    gltf['asset']['generator'] = 'EntityStudioExamples tools/cinderfall/build_xingqi.py'
    write_glb(path, gltf, out.binary)
    print('%s: %d bytes' % (path, os.path.getsize(path)))


def check(motion, takes, rests, hold):
    """The bow, the feet and the head are where the art has them all through every take; in the dodges, the way the bow
    points."""
    parent = parent_names(motion)
    worst_place = worst_turn = 0.0
    for name, (take, step) in takes.items():
        if name not in motion.anims:
            continue
        original, count = motion.take(name)
        made = {key: values for key, values in take.items() if key[0] != 'root'}
        for k in range(0, len(next(iter(take.values()))), 5):
            for bone in (BOW, 'foot_l', 'foot_r', 'head'):
                a = placed(parent, rests, original, k * step, bone, {})
                b = placed(parent, rests, made, k, bone, {BOW: (rests[BOW][0], hold)})
                if bone == BOW and name in TRAVELLING:
                    cos = sum(p * q for p, q in zip(qrot(a[1], (0, 0, 1)), qrot(b[1], (0, 0, 1))))
                    turned = math.degrees(math.acos(min(1.0, cos)))
                else:
                    turned = angle_deg(qmul(a[1], qconj(b[1])))
                worst_turn = max(worst_turn, turned)
                worst_place = max(worst_place, math.dist(a[0], b[0]))
    print('off the art by at most %.2e blocks and %.3f deg' % (worst_place, worst_turn))
    assert worst_place < 1e-3 and worst_turn < 0.05


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    build(sys.argv[1], sys.argv[2])
