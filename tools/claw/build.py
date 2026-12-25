"""blender -b --factory-startup --python build.py -- <assets folder> <stage...>: the arcade as the game reads it.

pieces: Clutch and all that moves, on one set of pictures; the turntable on its own.
room:   what stands still, in five sets, each a model and its pictures; kept in WORK/room.blend for the next ones.
light:  how the light of each lamp falls on them, one lamp group to a channel (see LAMPS), and the open sky in the alpha of <set>_orm.
probes: the same light on what may be anywhere, as it comes from six sides to places on two grids (see GRIDS).
round:  what shining things see about them, from the machine's middle and from before it.
models: what stands still as model files, and all that shines by itself, which no picture is baked for.
views:  the arcade as Blender sees it with all that, for a look.
"""
import importlib
import math
import os
import random
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
import numpy as np
from mathutils import Matrix, Vector

import kit
from joinery import G, TAU

args = sys.argv[sys.argv.index('--') + 1:]
ASSETS, STAGES = os.path.abspath(args[0]), args[1:]
WORK = os.path.abspath(os.environ.get('WORK', 'build/claw'))
kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/claw'))
PICTURES = f'{ASSETS}/textures/room'
QUICK = os.environ.get('QUICK')
# what is in each set, and how fine its pictures are
SETS = {'machine': (('machine.cabinet', 'neon.backs'), 2048), 'cage': (('machine.cage',), 2048), 'booth': (('arcade.booth', 'arcade.letters', 'arcade.wires', 'arcade.pictures'), 2048),
        'shop': (('arcade.shelf', 'arcade.pig', 'arcade.gum'), 2048), 'cabinets': (('arcade.cabinets',), 1536)}
SHELL = 1024
# what one looks at closely has more of its set's picture than its size asks for
FINER = {'poster_cinder': 4.0, 'poster_check': 4.0, 'poster_side': 4.0, 'poster_swamp': 4.0, 'poster_disco': 4.0, 'front': 1.8, 'collect': 1.6}


def made(names):
    parts = kit.Parts(3)
    for name in names:
        module, function = name.split('.')
        getattr(importlib.import_module(module), function)(parts)
    return parts


def bare(obj):
    """Without what only the baking needed."""
    obj.vertex_groups.clear()
    for layer in [a.name for a in obj.data.attributes if a.name in ('Own', 'Paint', 'Piece')]:
        obj.data.attributes.remove(obj.data.attributes[layer])


def model(name, obj, material):
    kit.dress(obj, kit.slot(material))
    bare(obj)
    obj.name = obj.data.name = name
    os.makedirs(f'{ASSETS}/es/sources', exist_ok=True)
    kit.export(f'{ASSETS}/es/sources/{name}.glb', [obj])


def smaller(name):
    """A normal is not worth as much as a colour."""
    path = f'{PICTURES}/{name}_normal.png'
    image = bpy.data.images.load(path)
    image.colorspace_settings.name = 'Non-Color'
    w, h = image.size
    a = np.empty(w * h * 4, np.float32)
    image.pixels.foreach_get(a)
    a = a.reshape(h // 2, 2, w // 2, 2, 4).mean((1, 3))
    bpy.data.images.remove(image)
    kit.keep(a[:, :, :3], path, False)


# ---- what moves

def pieces():
    import clutch
    start = time.time()
    kit.fresh()
    parts = kit.Parts(5)
    names = list(clutch.PIECES)
    for i, name in enumerate(names):
        have = len(parts.objects)
        clutch.PIECES[name](clutch.Mount(parts, i))
        # apart from each other, that none darkens another
        for obj in parts.objects[have:]:
            obj.data.transform(Matrix.Translation((3.0 * i, 0, 0)))
    whole = parts.joined('works')
    kit.unwrap(whole, 0.003)
    kit.bake_all(whole, 'works', PICTURES, 512 if QUICK else 1024, 0.3)
    for i, name in enumerate(names):
        bm = bmesh.new()
        bm.from_mesh(whole.data)
        number = bm.faces.layers.int['Piece']
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f[number] != i], context='FACES')
        bmesh.ops.transform(bm, matrix=Matrix.Translation((-3.0 * i, 0, 0)), verts=bm.verts)
        mesh = bpy.data.meshes.new(name)
        bm.to_mesh(mesh)
        bm.free()
        obj = bpy.data.objects.new(name, mesh)
        bpy.context.scene.collection.objects.link(obj)
        print('LOOK', name, sum(len(p.vertices) - 2 for p in mesh.polygons), 'triangles')
        model(name, obj, 'works')
    kit.fresh()
    parts = kit.Parts(5)
    clutch.turntable(clutch.Mount(parts, 0))
    whole = parts.joined('turntable')
    kit.unwrap(whole, 0.003)
    kit.bake_all(whole, 'turntable', PICTURES, 768, 0.5)
    model('turntable', whole, 'turntable')
    print('LOOK pieces', round(time.time() - start, 1), 's')


# ---- what stands still

def seen_from():
    """Places where an eye may be: before all of it, between what stands there, and in the machine."""
    rng = random.Random(4)
    out = [(rng.uniform(-3.8, 3.8), rng.uniform(0.25, 4.0), rng.uniform(1.4, 5.0)) for _ in range(260)]
    out += [(rng.uniform(-0.8, 0.8), rng.uniform(1.25, 3.05), rng.uniform(-0.8, 0.8)) for _ in range(70)]
    out += [(s * rng.uniform(1.15, 2.9), rng.uniform(0.25, 4.0), rng.uniform(-0.85, 1.4)) for s in (-1, 1) for _ in range(70)]
    return [G(*q) for q in out]


def lighter(objects):
    """Large sides that nobody can see are taken out: they would have as much of the pictures as those one sees."""
    scene = bpy.context.scene
    tree = bpy.context.evaluated_depsgraph_get()
    eyes = seen_from()
    for obj in objects:
        gone, lost = [], 0.0
        for face in obj.data.polygons:
            if face.area < 0.01:
                continue
            spots = [face.center.copy()] + [face.center.lerp(obj.data.vertices[v].co, k) for v in list(face.vertices)[::max(1, len(face.vertices) // 8)] for k in (0.5, 0.9)]

            def seen(eye):
                for spot in spots:
                    way = spot - eye
                    hit, at, *_ = scene.ray_cast(tree, eye, way.normalized(), distance=way.length + 0.01)
                    if not hit or (at - spot).length < 0.004:
                        return True
                return False
            if not any(seen(eye) for eye in eyes):
                gone.append(face.index)
                lost += face.area
        bm = bmesh.new()
        bm.from_mesh(obj.data)
        bm.faces.ensure_lookup_table()
        bmesh.ops.delete(bm, geom=[bm.faces[i] for i in gone], context='FACES')
        bm.to_mesh(obj.data)
        bm.free()
        print('LOOK', obj.name, len(gone), 'large sides are never seen,', round(lost, 2), 'of', round(lost + sum(f.area for f in obj.data.polygons), 2), 'square blocks')


def room():
    start = time.time()
    kit.fresh()
    objects = [made(functions).joined(name) for name, (functions, _) in SETS.items()]
    lighter(objects)
    for obj in objects:
        name, res = obj.name, SETS[obj.name][1]
        # alone: what stands about it does not darken it here
        for other in objects:
            other.hide_render = other != obj
        kit.unwrap(obj, 0.0022, finer=FINER)
        kit.bake_all(obj, name, PICTURES, res // 4 if QUICK else res, 1.0)
        smaller(name)
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons), 'triangles', round(time.time() - start, 1), 's')
    for obj in objects:
        obj.hide_render = False
    shell()
    bpy.ops.wm.save_as_mainfile(filepath=f'{WORK}/room.blend')


def shell():
    """The flat sides, on one picture of light: the floor, the back and the ceiling below each other, the two sides beside them."""
    import arcade
    parts = kit.Parts(1)
    arcade.shell(parts)
    places = ((0, 0, 8, 6), (0, 6.05, 8, 3.8), (8.05, 0, 3, 3.8), (8.05, 3.85, 3, 3.8), (0, 9.9, 8, 3))
    size = 12.95
    for obj, (u, v, w, h) in zip(parts.objects, places):
        layer = obj.data.uv_layers.new(name='UVMap')
        own = obj.data.attributes['Own'].data
        for loop in obj.data.loops:
            q = own[loop.vertex_index].vector
            layer.data[loop.index].uv = ((u + q[0] * w) / size, (v + q[1] * h) / size)
    parts.joined('shell')


# ---- light

def lamps():
    """Which lamps burn together. Each: a kind, its place, what it looks at or None, its size, its strength; all are white, for the game gives them their colours."""
    import arcade
    import machine
    import neon
    inside = [('area', (0, 3.285, z), (0, -1, 0), (1.44, 0.05), 60) for z in (-0.60, 0.60)]
    for sx in (-1, 1):
        for sz in (-1, 1):
            inside.append(('area', (sx * 0.855, 2.115, sz * 0.855), (-sx, 0, -sz), (0.02, 1.98), 3.0))
    # what the toys throw out of the glass
    for x, z in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        inside.append(('area', (x * 0.99, 2.1, z * 0.99), (x, 0, z), (1.6, 1.8), 9.0))
    warm = [('point', q, None, 0.034, 5.0) for q, *_ in arcade.string_bulbs()]
    warm += [('area', (-1.55 + 0.62 * i, 4.85, 1.66), (0, -0.25, 1), (0.42, 0.5), 9.0) for i in range(6)]
    warm += [('point', (x, 4.50, 1.60), None, 0.03, 0.8) for x in [-3.8 + 0.4 * i for i in range(20)]]
    # three behind the awning, that shine on what one plays with
    warm += [('area', (x, 4.30, 1.95), (-0.12 * x, -3.2, -2.0), (0.45, 0.30), 150.0) for x in (-2.7, 0.0, 2.7)]
    sign = []
    for places, r, colour, group in neon.lines():
        if group > 2:
            continue
        for a, b in list(zip(places, places[1:]))[::3]:
            q = tuple((x + y) / 2 for x, y in zip(a, b))
            sign.append(('point', (q[0], q[1], q[2] + 0.03), None, 0.016, 0.42))
    sign += [('point', (q[0] + d[0] * 0.03, q[1], q[2] + d[2] * 0.03), None, 0.016, 0.22) for q, d, row, _ in machine.bulbs()]
    side = [('area', (2.6, y - 0.014, -1.10), (0, -1, -0.55), (2.2, 0.02), 13) for y in (1.408, 2.108, 2.880)]
    side += [('point', (q[0], q[1], q[2] + 0.03), None, 0.016, 0.42) for q, d, row, _ in arcade.shelf_bulbs()]
    for z, _ in arcade.CABINETS:
        side.append(('area', (-3.93 + 0.46, 0.06 + 1.26, z), (0.95, 0.31, 0), (0.55, 0.45), 9))
        side.append(('area', (-3.93 + 0.61, 0.06 + 1.77, z), (1, 0, 0), (0.62, 0.17), 4))
    for places, r, colour, group in neon.lines():
        if group == 3:
            for a, b in list(zip(places, places[1:]))[::3]:
                side.append(('point', ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, a[2] + 0.02), None, 0.02, 0.9))
        elif group == 4:
            for a, b in zip(places, places[1:]):
                for t in (0.17, 0.5, 0.83):
                    side.append(('point', (a[0] - 0.02, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t), None, 0.02, 1.0))
    side += [('point', (-2.6 + s * 0.165, 1.33, -0.86), None, 0.05, 0.5) for s in (-1, 1)]
    return {'warm': warm, 'inside': inside, 'sign': sign, 'side': side}


ORDER = ('warm', 'inside', 'sign', 'side')
# what is white in each channel, in watts a square metre
FULL = {'warm': 7.0, 'inside': 30.0, 'sign': 9.0, 'side': 12.0}


def burning(group):
    made_ = []
    for kind, at, to, size, strength in group:
        data = bpy.data.lights.new('lamp', kind.upper())
        data.energy = strength
        obj = bpy.data.objects.new('lamp', data)
        obj.location = G(*at)
        if kind == 'area':
            data.shape, data.size, data.size_y = 'RECTANGLE', size[0], size[1]
            way = G(*to).normalized()
            obj.rotation_mode = 'QUATERNION'
            turn = way.to_track_quat('-Z', 'Z' if abs(way.z) < 0.9 else 'Y')
            obj.rotation_quaternion = turn
            # its breadth is told along the lying axis
            side_ = turn @ Vector((1, 0, 0))
            if size[0] > size[1] and abs(side_.z) > 0.7:
                data.size, data.size_y = size[1], size[0]
        else:
            data.shadow_soft_size = size
        bpy.context.scene.collection.objects.link(obj)
        made_.append(obj)
    return made_


def grey():
    material = bpy.data.materials.new('grey')
    n = kit.Nodes(material)
    out, bsdf = n.new('ShaderNodeOutputMaterial'), n.new('ShaderNodeBsdfDiffuse', {'Color': (0.42, 0.42, 0.42)})
    n.set(out.inputs['Surface'], bsdf.outputs[0])
    n.tree.nodes.active = n.new('ShaderNodeTexImage')
    return material


def fallen(obj, res, samples, margin=8):
    """What light falls on each place of it, bounced as well, whatever colour it has."""
    scene = bpy.context.scene
    wide, high = res if hasattr(res, '__len__') else (res, res)
    image = bpy.data.images.new('bake', wide, high, float_buffer=True, is_data=True)
    for slot in obj.material_slots:
        slot.material.node_tree.nodes.active.image = image
    kit.select([obj])
    scene.cycles.samples, scene.cycles.use_denoising = samples, False
    bake = scene.render.bake
    bake.use_clear, bake.margin = True, margin
    bpy.ops.object.bake(type='DIFFUSE', pass_filter={'DIRECT', 'INDIRECT'})
    pixels = np.empty(wide * high * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    return pixels.reshape(high, wide, 4)[:, :, :3].mean(2)


def soothed(a):
    """Single dots that a lamp close by made too bright are brought back to what is about them."""
    stack = np.stack([np.roll(np.roll(a, dy, 0), dx, 1) for dy in (-1, 0, 1) for dx in (-1, 0, 1)])
    middle = np.median(stack, 0)
    calm = np.where(np.abs(a - middle) > 0.35 * middle + 0.004, middle, a)
    stack = np.stack([np.roll(np.roll(calm, dy, 0), dx, 1) for dy in (-1, 0, 1) for dx in (-1, 0, 1)])
    weight = np.exp(-((stack - calm) / (0.12 * calm + 0.02)) ** 2) * np.array([1, 2, 1, 2, 4, 2, 1, 2, 1])[:, None, None]
    calm = (stack * weight).sum(0) / weight.sum(0)
    # and what is left of the grain, further and further about, but never over an edge
    for far in (2, 4):
        stack = np.stack([np.roll(np.roll(calm, dy * far, 0), dx * far, 1) for dy in (-1, 0, 1) for dx in (-1, 0, 1)])
        weight = np.exp(-((stack - calm) / (0.10 * calm + 0.008)) ** 2) * np.array([1, 2, 1, 2, 4, 2, 1, 2, 1])[:, None, None]
        calm = (stack * weight).sum(0) / weight.sum(0)
    return calm


def darkened():
    """All that stands still, grey, with no light but what is put there."""
    bpy.ops.wm.open_mainfile(filepath=f'{WORK}/room.blend')
    prefs = bpy.context.preferences.addons['cycles'].preferences
    prefs.compute_device_type = 'OPTIX'
    prefs.get_devices()
    for device in prefs.devices:
        device.use = device.type == 'OPTIX'
    scene = bpy.context.scene
    scene.cycles.device = 'GPU'
    scene.cycles.max_bounces, scene.cycles.diffuse_bounces, scene.cycles.sample_clamp_indirect = 6, 5, 6.0
    scene.world = bpy.data.worlds.new('dark')
    scene.world.use_nodes = True
    scene.world.node_tree.nodes['Background'].inputs[0].default_value = (0, 0, 0, 1)
    for name in (*SETS, 'shell'):
        kit.dress(bpy.data.objects[name], grey())
    # the earth, that no light comes from below
    earth = bpy.data.objects.new('earth', bpy.data.meshes.new('earth'))
    bm = kit.put(kit.box(60, 60, 0.02), (0, 0, -0.04))
    bm.to_mesh(earth.data)
    scene.collection.objects.link(earth)
    earth.data.materials.append(grey())
    return scene


def light():
    start = time.time()
    scene = darkened()
    ground = scene.world.node_tree.nodes['Background']
    objects = [bpy.data.objects[name] for name in (*SETS, 'shell')]
    groups = lamps()
    fallen_ = {obj.name: [] for obj in objects}
    res = {obj.name: (SHELL if obj.name == 'shell' else SETS[obj.name][1] // 2) // (4 if QUICK else 1) for obj in objects}
    samples = 64 if QUICK else 2048
    for group in (*ORDER, 'sky'):
        ground.inputs[0].default_value, ground.inputs[1].default_value = (1, 1, 1, 1), 1.0 if group == 'sky' else 0.0
        burn = [] if group == 'sky' else burning(groups[group])
        for obj in objects:
            a = soothed(fallen(obj, res[obj.name], samples))
            full = 1.0 if group == 'sky' else FULL[group] / math.pi
            fallen_[obj.name].append(a / full)
            print('LOOK', group, obj.name, 'half are under', round(float(np.median(a / full)), 3), 'a hundredth over', round(float(np.quantile(a / full, 0.99)), 3), round(time.time() - start, 1), 's')
        for lamp in burn:
            bpy.data.objects.remove(lamp)
    for name, maps in fallen_.items():
        four = np.sqrt(np.clip(np.stack(maps[:4], 2), 0, 1))
        kit.keep(four[:, :, :3], f'{PICTURES}/{name}_light.png', False, four[:, :, 3])
        sky = np.clip(maps[4], 0, 1)
        np.save(f'{WORK}/{name}_sky.npy', sky)
        if name == 'shell':
            kit.keep(np.repeat(sky[:, :, None], 3, 2), f'{PICTURES}/{name}_sky.png', False)
            continue
        with_sky(name, sky)


def with_sky(name, sky):
    path = f'{PICTURES}/{name}_orm.png'
    image = bpy.data.images.load(path)
    image.colorspace_settings.name, image.alpha_mode = 'Non-Color', 'CHANNEL_PACKED'
    w, h = image.size
    a = np.empty(w * h * 4, np.float32)
    image.pixels.foreach_get(a)
    bpy.data.images.remove(image)
    a = a.reshape(h, w, 4)
    kit.keep(a[:, :, :3], path, False, sky)


# least corner, how many places, how far apart: the arcade, and the inside of the machine. The game has the same numbers
GRIDS = (((-3.9, 0.10, -1.5), (20, 12, 11), (7.8 / 19, 0.40, 0.40)), ((-0.80, 1.12, -0.80), (11, 12, 11), (0.16, 2.0 / 11, 0.16)))
WIDE, HIGH = 192, 132
SIDES = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))


def probes():
    """Little dice, whose sides are a dot of the picture each: for every grid a block, its columns a side's x after the other, its rows z after z
    for one height after the other."""
    start = time.time()
    scene = darkened()
    bm = bmesh.new()
    uv = bm.loops.layers.uv.new('UVMap')
    where, x0, r = [], 0, 0.002
    for low, many, step in GRIDS:
        nx, ny, nz = many
        for iy in range(ny):
            for iz in range(nz):
                for ix in range(nx):
                    at = Vector([a + b * i for a, b, i in zip(low, step, (ix, iy, iz))])
                    where.append((x0, nx, iy * nz + iz, ix, at, (iy, iz)))
                    for f, side in enumerate(SIDES):
                        out = Vector(side)
                        u = Vector((0, 1, 0)) if abs(out.y) < 0.5 else Vector((1, 0, 0))
                        v = out.cross(u)
                        px, py = x0 + f * nx + ix, iy * nz + iz
                        face = bm.faces.new([bm.verts.new(G(*(at + (out + u * a + v * b) * r))) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))])
                        for loop, (a, b) in zip(face.loops, ((0, 0), (1, 0), (1, 1), (0, 1))):
                            loop[uv].uv = ((px + a) / WIDE, (py + b) / HIGH)
        x0 += 6 * nx
    bm.normal_update()
    dice = bpy.data.objects.new('dice', bpy.data.meshes.new('dice'))
    bm.to_mesh(dice.data)
    bm.free()
    # what is within something solid sees the backs of its sides
    tree = bpy.context.evaluated_depsgraph_get()
    buried = []
    for x0, nx, row, ix, at, (iy, iz) in where:
        backs = 0
        for side in SIDES:
            hit, _, normal, *_ = scene.ray_cast(tree, G(*at), G(*side), distance=1.5)
            backs += hit and normal.dot(G(*side)) > 0
        buried.append(backs >= 3)
    scene.collection.objects.link(dice)
    dice.data.materials.append(grey())
    four = []
    for group in ORDER:
        burn = burning(lamps()[group])
        four.append(fallen(dice, (WIDE, HIGH), 64 if QUICK else 2048, 0) / (2 * FULL[group] / math.pi))
        for lamp in burn:
            bpy.data.objects.remove(lamp)
        print('LOOK probes', group, 'half are under', round(float(np.median(four[-1])), 3), 'most', round(float(four[-1].max()), 3), round(time.time() - start, 1), 's')
    a = np.stack(four, 2)
    x0 = 0
    for number, (low, (nx, ny, nz), step) in enumerate(GRIDS):
        own = np.array([b for b, w in zip(buried, where) if w[0] == x0]).reshape(ny, nz, nx)
        print('LOOK probes', int(own.sum()), 'of', own.size, 'are buried')
        for f in range(6):
            part = a[:, x0 + f * nx:x0 + (f + 1) * nx].reshape(ny, nz, nx, 4)
            known = ~own
            while not known.all():
                total, count = np.zeros_like(part), np.zeros(known.shape)
                for axis in range(3):
                    for by in (-1, 1):
                        there = np.roll(known, by, axis)
                        edge = [slice(None)] * 3
                        edge[axis] = 0 if by == 1 else -1
                        there[tuple(edge)] = False
                        total += np.roll(part, by, axis) * there[..., None]
                        count += there
                new = ~known & (count > 0)
                part[new] = total[new] / count[new][:, None]
                known |= new
            a[:, x0 + f * nx:x0 + (f + 1) * nx] = part.reshape(HIGH, nx, 4)
        x0 += 6 * nx
    a = np.sqrt(np.clip(a, 0, 1))
    # its first row is the first of the picture
    kit.keep(a[::-1, :, :3], f'{PICTURES}/probes.png', False, a[::-1, :, 3])


# ---- as it looks

COLOURS = {'warm': (1.0, 0.62, 0.30), 'inside': (1.0, 0.90, 0.74), 'sign': (1.0, 0.24, 0.52), 'side': (0.75, 0.62, 0.72)}


def lit():
    """The arcade with its pictures on, its lamps burning, for the camera."""
    bpy.ops.wm.open_mainfile(filepath=f'{WORK}/room.blend')
    import arcade
    import machine
    import neon
    prefs = bpy.context.preferences.addons['cycles'].preferences
    prefs.compute_device_type = 'OPTIX'
    prefs.get_devices()
    for device in prefs.devices:
        device.use = device.type == 'OPTIX'
    scene = bpy.context.scene
    scene.cycles.device = 'GPU'
    scene.world = bpy.data.worlds.new('dark')
    scene.world.use_nodes = True
    scene.world.node_tree.nodes['Background'].inputs[0].default_value = (0.02, 0.03, 0.08, 1)
    scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.5
    for name in SETS:
        maps = {which: f'{PICTURES}/{name}{end}.png' for which, end in (('base', ''), ('normal', '_normal'), ('orm', '_orm'))}
        kit.dress(bpy.data.objects[name], kit.finished(name + '_done', maps, 3.0))
    flat = bpy.data.objects['shell']
    flat.data.materials.clear()
    for name, tile in (('carpet', 0.5), ('wallpaper', 1.0), (None, 1.0)):
        material = bpy.data.materials.new(f'flat_{name}')
        n = kit.Nodes(material)
        out, bsdf = n.new('ShaderNodeOutputMaterial'), n.new('ShaderNodeBsdfPrincipled', {'Roughness': 0.9})
        n.set(out.inputs['Surface'], bsdf.outputs[0])
        if name:
            at = n.new('ShaderNodeSeparateXYZ', {'Vector': n.new('ShaderNodeNewGeometry').outputs['Position']})
            u = at.outputs['X'] if name == 'carpet' else n.math('ADD', at.outputs['X'], at.outputs['Y'])
            uv = n.new('ShaderNodeCombineXYZ', {'X': n.math('MULTIPLY', u, tile), 'Y': n.math('MULTIPLY', at.outputs['Y' if name == 'carpet' else 'Z'], tile)})
            picture = n.new('ShaderNodeTexImage', {'Vector': uv.outputs[0]}, image=bpy.data.images.load(f"{kit.DRAWN['folder']}/{name}.png"))
            picture.image.alpha_mode = 'CHANNEL_PACKED'
            n.set(bsdf.inputs['Base Color'], picture.outputs['Color'])
            if name == 'carpet':
                n.set(bsdf.inputs['Emission Color'], picture.outputs['Color'])
                n.set(bsdf.inputs['Emission Strength'], n.math('MULTIPLY', n.math('SUBTRACT', 1.0, picture.outputs['Alpha']), 0.5))
        else:
            n.set(bsdf.inputs['Base Color'], (0.02, 0.018, 0.05))
        flat.data.materials.append(material)
    for polygon, index in zip(flat.data.polygons, (0, 1, 1, 1, 2)):
        polygon.material_index = index
    # the tubes, the bulbs, the two pictures
    parts = kit.Parts()
    neon.tubes(parts)
    arcade.shelf_strips(parts)
    arcade.screens(parts)
    for q, d, row, _ in machine.bulbs() + arcade.shelf_bulbs() + arcade.string_bulbs() + arcade.brow_bulbs():
        parts.add(kit.put(kit.ball(0.034 if row == 3 else 0.017, n=10, m=6), G(*q)), 'bulb', 'root')
    for material in bpy.data.materials:
        if material.name in ('neon', 'tubes', 'screen', 'bulb'):
            n = kit.Nodes(material)
            out, shine = n.new('ShaderNodeOutputMaterial'), n.new('ShaderNodeEmission')
            n.set(out.inputs['Surface'], shine.outputs[0])
            shine.inputs['Strength'].default_value = {'neon': 5.0, 'tubes': 4.0, 'screen': 1.2, 'bulb': 5.0}[material.name]
            if material.name == 'neon':
                n.set(shine.inputs['Color'], n.new('ShaderNodeAttribute', attribute_name='Tint').outputs['Color'])
            elif material.name == 'screen':
                own = n.new('ShaderNodeSeparateXYZ', {'Vector': n.new('ShaderNodeAttribute', attribute_name='Own').outputs['Vector']})
                uv = n.new('ShaderNodeCombineXYZ', {'X': n.math('ADD', n.math('MULTIPLY', own.outputs['X'], 0.125), 0.5), 'Y': n.math('ADD', n.math('MULTIPLY', own.outputs['Y'], 0.5), n.math('SUBTRACT', 0.5, n.math('MULTIPLY', own.outputs['Z'], 0.5)))})
                n.set(shine.inputs['Color'], n.new('ShaderNodeTexImage', {'Vector': uv.outputs[0]}, image=bpy.data.images.load(f"{kit.DRAWN['folder']}/screens.png"), interpolation='Closest').outputs['Color'])
            else:
                shine.inputs['Color'].default_value = (1.0, 0.78, 0.48, 1)
    for group, own in lamps().items():
        for lamp in burning(own):
            lamp.data.color = COLOURS[group]
            lamp.visible_camera = lamp.visible_glossy = False
    return scene


def camera(scene, at, to, lens=30):
    obj = bpy.data.objects.new('eye', bpy.data.cameras.new('eye'))
    obj.location = G(*at)
    obj.rotation_euler = (G(*to) - G(*at)).to_track_quat('-Z', 'Y').to_euler()
    obj.data.lens, obj.data.clip_start = lens, 0.02
    scene.collection.objects.link(obj)
    scene.camera = obj
    return obj


def round_():
    """Two pictures all round, 512 by 256: up is their top, and their middle looks to the player, +z. Bright things are kept: what is kept is the root of
    a quarter of the light."""
    scene = lit()
    scene.view_settings.view_transform = 'Raw'
    for name, at in (('machine', (0, 1.95, 0)), ('room', (0.0, 1.9, 2.3))):
        eye = camera(scene, at, (at[0], at[1], at[2] + 1))
        eye.data.type = 'PANO'
        eye.data.panorama_type = 'EQUIRECTANGULAR'
        scene.cycles.samples, scene.cycles.use_denoising = 256, True
        scene.render.resolution_x, scene.render.resolution_y = 1024, 512
        scene.render.image_settings.file_format = 'OPEN_EXR'
        scene.render.filepath = f'{WORK}/round_{name}.exr'
        bpy.ops.render.render(write_still=True)
        image = bpy.data.images.load(f'{WORK}/round_{name}.exr')
        a = np.empty(1024 * 512 * 4, np.float32)
        image.pixels.foreach_get(a)
        a = np.maximum(a.reshape(256, 2, 512, 2, 4).mean((1, 3))[:, :, :3], 0)
        kit.keep(np.sqrt(np.clip(a / 4, 0, 1)), f'{PICTURES}/round_{name}.png', False)
        print('LOOK round', name, 'middle', float(np.median(a)), 'most', float(a.max()))


def views():
    scene = lit()
    scene.view_settings.view_transform, scene.view_settings.look = 'AgX', 'AgX - Punchy'
    scene.render.image_settings.file_format = 'PNG'
    scene.cycles.samples, scene.cycles.use_denoising = 128, True
    scene.render.resolution_x, scene.render.resolution_y = 1280, 720
    out = os.path.abspath(os.environ.get('LOOK', WORK))
    for name, at, to, lens in (('front', (0, 1.75, 6.6), (0, 2.3, 0), 24), ('guest', (0.9, 1.68, 3.3), (-0.5, 1.75, 0), 24), ('play', (0, 2.55, 2.95), (0, 1.80, 0), 21), ('left', (0.6, 1.7, 2.6), (-3.2, 1.4, -0.4), 26),
                               ('right', (0.2, 1.7, 2.8), (3.0, 1.7, -0.8), 26)):
        camera(scene, at, to, lens)
        scene.render.filepath = f'{out}/view_{name}.png'
        bpy.ops.render.render(write_still=True)
        print('LOOK view', name)


# ---- as files

GLASS = 0.898


def models():
    import arcade
    import machine
    import neon
    from joinery import sheet
    from machine import CHUTE_WALL, CHUTE_X, CHUTE_Z, FLOOR, HALF
    bpy.ops.wm.open_mainfile(filepath=f'{WORK}/room.blend')
    for name in SETS:
        model(name, bpy.data.objects[name], name)
    flat = bpy.data.objects['shell']
    flat.data.materials.clear()
    for name in ('carpet', 'wallpaper', 'ceiling'):
        flat.data.materials.append(kit.slot(name))
    for polygon, index in zip(flat.data.polygons, (0, 1, 1, 1, 2)):
        polygon.material_index = index
    alone('shell', flat)
    # what shines: a corner's colour is its light and which it goes with (neon.tubes), or a bulb's row and its place in it, in eighths
    kit.fresh()
    parts = kit.Parts()
    neon.tubes(parts)
    arcade.shelf_strips(parts)
    arcade.screens(parts)
    for q, _, row, phase in machine.bulbs() + arcade.shelf_bulbs() + arcade.string_bulbs() + arcade.brow_bulbs():
        bm = kit.put(kit.ball(0.034 if row == 3 else 0.017, n=10 if row == 3 else 7, m=6 if row == 3 else 5), G(*q))
        layer = bm.verts.layers.float_color.new('Tint')
        for v in bm.verts:
            v[layer] = (row / 8, round(phase * 2) % 8 / 8, 0.0, 1.0)
        parts.add(bm, 'bulb', 'root', smooth=180)
    shining = parts.joined('shining')
    data = shining.data
    slots = [s.material.name for s in shining.material_slots]
    own = data.attributes['Own'].data if 'Own' in data.attributes else None
    tint = data.color_attributes['Tint']
    layer = data.uv_layers.new(name='UVMap')
    for polygon in data.polygons:
        name = slots[polygon.material_index]
        for i in polygon.loop_indices:
            v = data.loops[i].vertex_index
            if name == 'tubes':
                tint.data[v].color = (1.0, 0.70, 0.38, 5 / 8)
            elif name == 'screen':
                x, y, which = own[v].vector
                layer.data[i].uv = (x / 8, (y + 1 - which) / 2)
                tint.data[v].color = (which, 0, 0, 1)
    told(data)
    print('LOOK shining', slots)
    alone('shining', shining)
    # the panes: the machine's three, and the chute's two walls
    kit.fresh()
    parts = kit.Parts()
    k, low, high = GLASS, 1.085, 3.14
    panes = [((-k, low, k), (k, low, k), (k, high, k), (-k, high, k)), ((k, low, k), (k, low, -k), (k, high, -k), (k, high, k)), ((-k, low, -k), (-k, low, k), (-k, high, k), (-k, high, -k))]
    chute = FLOOR + CHUTE_WALL
    panes += [((CHUTE_X, FLOOR, HALF), (CHUTE_X, FLOOR, CHUTE_Z), (CHUTE_X, chute, CHUTE_Z), (CHUTE_X, chute, HALF)), ((-HALF, FLOOR, CHUTE_Z), (CHUTE_X, FLOOR, CHUTE_Z), (CHUTE_X, chute, CHUTE_Z), (-HALF, chute, CHUTE_Z))]
    for i, corners in enumerate(panes):
        parts.add(sheet(corners), 'glass', 'root', open_=True)
    glass = parts.joined('glass')
    pictured(glass)
    for i, polygon in enumerate(glass.data.polygons):
        for v in polygon.vertices:
            glass.data.color_attributes['Tint'].data[v].color = (1.0 if i < 3 else 0.0, 0, 0, 1)
    alone('glass', glass)
    kit.fresh()
    parts = kit.Parts()
    r = 0.20
    parts.add(sheet(((-r, 0, r), (r, 0, r), (r, 0, -r), (-r, 0, -r))), 'landing', 'root', open_=True)
    ring = parts.joined('landing')
    pictured(ring)
    alone('landing', ring)
    airs()


# what a wall of light is on: its middle, the ways to its right and up, half its breadth and height, and its place in the picture: left, foot, breadth, height
AIR = ((0, (0, 4.05, 0.505), (1, 0, 0), 1.30, 0.75, (0, 224, 499, 288)), (1, (-2.62, 3.10, -1.49), (1, 0, 0), 1.00, 0.75, (0, 0, 256, 192)), (2, (3.92, 3.02, 0.01), (0, 0, 1), 0.75, 1.00, (260, 0, 156, 208)))


def soft(a, wide):
    n = max(1, int(wide * 3.2))
    bell = np.exp(-0.5 * (np.arange(-n, n + 1) / wide) ** 2)
    bell /= bell.sum()
    for axis in (0, 1):
        a = np.apply_along_axis(lambda row: np.convolve(row, bell, 'same'), axis, a)
    return a


def air():
    """What the tubes throw into the air: their lines, blurred. On the machine's name those that go together in a channel each."""
    import neon
    whole = np.zeros((512, 512, 3))
    for part, middle, right, bx, by, (x0, y0, wide, high) in AIR:
        a = np.zeros((high, wide, 3))
        scale = wide / (2 * bx)
        for places, r, colour, group in neon.lines():
            if (0 if group < 3 else group - 2) != part:
                continue
            dye = np.eye(3)[group] if part == 0 else np.array(colour)
            for p, q in zip(places, places[1:]):
                p, q = Vector(p), Vector(q)
                steps = max(1, int((q - p).length * scale * 3))
                for i in range(steps):
                    d = p.lerp(q, i / steps) - Vector(middle)
                    x, y = (d.dot(Vector(right)) / bx + 1) / 2 * wide, (d.y / by + 1) / 2 * high
                    if 0 <= x < wide and 0 <= y < high:
                        a[int(y), int(x)] += dye * (q - p).length / steps * scale * (r / 0.0135)
        for c in range(3):
            one = a[:, :, c]
            a[:, :, c] = 1.5 * soft(one, 0.016 * scale) + 4.0 * soft(one, 0.05 * scale) + 5.0 * soft(one, 0.12 * scale)
        # nothing is left of it at its edge
        def ends(n):
            near = np.clip(3.0 * np.minimum(np.linspace(0, 1, n), np.linspace(1, 0, n)), 0, 1)
            return near * near * (3 - 2 * near)
        fades = (ends(wide)[None, :] * ends(high)[:, None])[:, :, None]
        whole[y0:y0 + high, x0:x0 + wide] = a * fades
    print('LOOK air, most', whole.max(), 'a hundredth over', np.quantile(whole, 0.99))
    kit.keep(np.sqrt(np.clip(whole / 1.6, 0, 1)), f'{PICTURES}/air.png', False)


def airs():
    """The walls of light, and a small one before each lamp."""
    import arcade
    import machine
    from joinery import sheet
    air()
    kit.fresh()
    parts = kit.Parts()

    def wall(at, right, up, bx, by, uvs, mark):
        at, right, up = Vector(at), Vector(right), Vector(up)
        bm = sheet([at + right * (a * bx) + up * (b * by) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))], uvs)
        layer = bm.verts.layers.float_color.new('Tint')
        for v in bm.verts:
            v[layer] = mark
        parts.add(bm, 'air', 'root', open_=True)
    for part, middle, right, bx, by, (x0, y0, wide, high) in AIR:
        u, v, u1, v1 = x0 / 512, y0 / 512, (x0 + wide) / 512, (y0 + high) / 512
        wall(middle, right, (0, 1, 0), bx, by, ((u, v), (u1, v), (u1, v1), (u, v1)), (part / 8, 0, 0, 1))
    full = ((0, 0), (1, 0), (1, 1), (0, 1))
    for q, d, row, phase in machine.bulbs() + arcade.shelf_bulbs() + arcade.string_bulbs() + arcade.brow_bulbs():
        # those that hang are seen from the front
        out = Vector(d) if row != 3 else Vector((0, 0, 1))
        r = 0.16 if row == 3 else 0.075
        right = Vector((0, 1, 0)).cross(out)
        wall(Vector(q) + out * 0.022, right, (0, 1, 0), r, r, full, (row / 8, round(phase * 2) % 8 / 8, 1.0, 1.0))
    whole = parts.joined('air')
    pictured(whole)
    alone('air', whole)


def pictured(obj):
    """Its place in the picture is what the corners were told."""
    data = obj.data
    layer = data.uv_layers.new(name='UVMap')
    for loop in data.loops:
        layer.data[loop.index].uv = data.attributes['Own'].data[loop.vertex_index].vector[:2]
    if 'Tint' not in data.color_attributes:
        data.color_attributes.new('Tint', 'FLOAT_COLOR', 'POINT')
    told(data)


def told(data):
    """The corners' colours go along into the file: the exporter takes those that are drawn, not those that are being painted."""
    index = list(data.color_attributes.keys()).index('Tint')
    data.color_attributes.active_color_index = data.color_attributes.render_color_index = index


def alone(name, obj):
    """With the materials it has."""
    bare(obj)
    obj.name = obj.data.name = name
    os.makedirs(f'{ASSETS}/es/sources', exist_ok=True)
    kit.export(f'{ASSETS}/es/sources/{name}.glb', [obj])


for stage in STAGES:
    {'pieces': pieces, 'room': room, 'light': light, 'probes': probes, 'round': round_, 'views': views, 'models': models}[stage]()
