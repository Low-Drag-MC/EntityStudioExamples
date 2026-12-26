"""What the chess set's Blender scripts share: parts, the two courts' baked materials, rigs, clips, previews, export.

Blender 5.x, background. A model faces -Y with Z up and its left at +X, which the glTF export turns to face +Z.
"""
import math
import os

import bpy
import bmesh
import numpy as np
from mathutils import Matrix, Quaternion, Vector
from mathutils import noise

FPS = 30


def fresh():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    prefs = bpy.context.preferences.addons['cycles'].preferences
    prefs.compute_device_type = 'OPTIX'
    prefs.get_devices()
    for device in prefs.devices:
        device.use = device.type == 'OPTIX'
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.device = 'GPU'
    scene.render.fps = FPS
    return scene


# ---- parts: closed meshes, each of one material and one bone (or weighted by a function of the place)

class Parts:
    """Meshes gathered under a name, a material and what they hang from."""

    def __init__(self):
        self.objects = []

    def add(self, bm, material, bone, smooth=35, bevel=0.0, segments=1, at=None, name=None, mirror=False):
        if at is not None:
            bmesh.ops.transform(bm, matrix=at, verts=bm.verts)
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        copies = [(bm, bone)]
        if mirror:
            other = bm.copy()
            bmesh.ops.transform(other, matrix=Matrix.Scale(-1, 4, (1, 0, 0)), verts=other.verts)
            bmesh.ops.reverse_faces(other, faces=other.faces)
            copies.append((other, swap(bone)))
        for each, hung in copies:
            mesh = bpy.data.meshes.new(name or 'part')
            each.to_mesh(mesh)
            each.free()
            obj = bpy.data.objects.new(name or 'part', mesh)
            bpy.context.scene.collection.objects.link(obj)
            mesh.materials.append(slot(material))
            if bevel > 0:
                mod = obj.modifiers.new('bevel', 'BEVEL')
                mod.width, mod.segments, mod.limit_method = bevel, segments, 'ANGLE'
                mod.angle_limit = math.radians(32)
                mod.use_clamp_overlap = True
            apply(obj)
            shade(obj, smooth)
            weigh(obj, hung)
            self.objects.append(obj)
        return self

    def joined(self, name):
        select(self.objects)
        if len(self.objects) > 1:
            bpy.ops.object.join()
        obj = bpy.context.view_layer.objects.active
        obj.name = obj.data.name = name
        return obj


def swap(bone):
    if callable(bone):
        return lambda p: {swap(b): w for b, w in bone(Vector((-p.x, p.y, p.z))).items()}
    if bone.endswith('.L'):
        return bone[:-2] + '.R'
    if bone.endswith('.R'):
        return bone[:-2] + '.L'
    return bone


def slot(name):
    return bpy.data.materials.get(name) or bpy.data.materials.new(name)


def select(objects):
    bpy.ops.object.select_all(action='DESELECT')
    for obj in objects:
        obj.select_set(True)
    bpy.context.view_layer.objects.active = objects[0]


def apply(obj):
    if not obj.modifiers:
        return
    deps = bpy.context.evaluated_depsgraph_get()
    mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(deps))
    old = obj.data
    obj.modifiers.clear()
    obj.data = mesh
    bpy.data.meshes.remove(old)


def shade(obj, angle):
    mesh = obj.data
    mesh.polygons.foreach_set('use_smooth', [True] * len(mesh.polygons))
    bm = bmesh.new()
    bm.from_mesh(mesh)
    limit = math.radians(angle)
    for edge in bm.edges:
        edge.smooth = len(edge.link_faces) == 2 and edge.calc_face_angle(0) < limit
    bm.to_mesh(mesh)
    bm.free()


def weigh(obj, bone):
    groups = {}

    def group(name):
        if name not in groups:
            groups[name] = obj.vertex_groups.new(name=name)
        return groups[name]

    if not callable(bone):
        group(bone).add(range(len(obj.data.vertices)), 1.0, 'REPLACE')
        return
    for vertex in obj.data.vertices:
        shares = {b: w for b, w in bone(vertex.co).items() if w > 1e-3}
        total = sum(shares.values())
        for name, weight in shares.items():
            group(name).add([vertex.index], weight / total, 'REPLACE')


def between(low, high, z):
    """0 at low and under, 1 at high and over, eased."""
    t = min(1.0, max(0.0, (z - low) / (high - low)))
    return t * t * (3 - 2 * t)


def chain(names, heights):
    """Weights down a chain of bones by height: names[i] owns heights[i], blended to the next."""
    def of(p):
        z = p.z
        if z >= heights[0]:
            return {names[0]: 1.0}
        for i in range(len(names) - 1):
            if z >= heights[i + 1]:
                t = between(heights[i + 1], heights[i], z)
                return {names[i]: t, names[i + 1]: 1 - t}
        return {names[-1]: 1.0}
    return of


# ---- shapes

def place(loc=(0, 0, 0), rot=(0, 0, 0), scale=(1, 1, 1)):
    """rot in degrees: lean forward (X), lean left (Y), turn left (Z)."""
    turn = Matrix.Rotation(math.radians(rot[2]), 4, 'Z') @ Matrix.Rotation(math.radians(rot[1]), 4, 'Y') \
        @ Matrix.Rotation(math.radians(rot[0]), 4, 'X')
    if not hasattr(scale, '__len__'):
        scale = (scale,) * 3
    return Matrix.Translation(loc) @ turn @ Matrix.Diagonal((*scale, 1))


def toward(start, end, roll=0.0):
    """Takes +Z at the origin to run from start to end."""
    start, end = Vector(start), Vector(end)
    turn = (end - start).to_track_quat('Z', 'Y').to_matrix().to_4x4()
    return Matrix.Translation(start) @ turn @ Matrix.Rotation(math.radians(roll), 4, 'Z')


def rings(loops, close=False, caps=True):
    """A skin over loops of points, all of the same count."""
    bm = bmesh.new()
    rows = [[bm.verts.new(p) for p in loop] for loop in loops]
    n = len(rows[0])
    pairs = list(zip(rows, rows[1:])) + ([(rows[-1], rows[0])] if close else [])
    for low, high in pairs:
        for i in range(n):
            j = (i + 1) % n
            face = [low[i], low[j], high[j], high[i]]
            bm.faces.new(face)
    if caps and not close:
        bm.faces.new(list(reversed(rows[0])))
        bm.faces.new(rows[-1])
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
    bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-5)
    return bm


def oval(rx, ry, z=0.0, n=20, power=2.0, cx=0.0, cy=0.0, wave=None):
    """A superellipse: 2 is an ellipse, 4 nearly a box."""
    points = []
    for i in range(n):
        a = 2 * math.pi * i / n
        c, s = math.cos(a), math.sin(a)
        k = 1.0 if wave is None else wave(a)
        points.append(Vector((cx + k * rx * math.copysign(abs(c) ** (2 / power), c),
                              cy + k * ry * math.copysign(abs(s) ** (2 / power), s), z)))
    return points


def lathe(profile, n=18, power=2.0, squash=1.0, wave=None):
    """profile: (radius, height) from the foot up."""
    return rings([oval(max(r, 1e-4), max(r * squash, 1e-4), z, n, power, wave=wave) for r, z in profile])


def loft(sections, n=16, power=2.0, wave=None):
    """sections: (cx, cy, z, rx, ry) from the foot up."""
    return rings([oval(rx, ry, z, n, power, cx, cy, wave) for cx, cy, z, rx, ry in sections])


def box(x, y, z, taper=1.0, taper_y=None):
    """Centred in x and y, standing on z = 0; taper is the top's size as a share of the foot's."""
    ty = taper if taper_y is None else taper_y
    foot = [(-x / 2, -y / 2, 0), (x / 2, -y / 2, 0), (x / 2, y / 2, 0), (-x / 2, y / 2, 0)]
    head = [(px * taper, py * ty, z) for px, py, _ in foot]
    return rings([foot, head])


def ball(rx, ry=None, rz=None, n=14, m=8):
    ry, rz = ry or rx, rz or rx
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=n, v_segments=m, radius=1.0)
    bmesh.ops.transform(bm, matrix=Matrix.Diagonal((rx, ry, rz, 1)), verts=bm.verts)
    return bm


def slab(outline, thick):
    """A flat outline in x and z, given a thickness along y about 0."""
    return rings([[(x, thick / 2, z) for x, z in outline], [(x, -thick / 2, z) for x, z in outline]])


def tube(points, radii, n=8, power=2.0, flat=1.0):
    """A skin along a path; flat squashes it across the path's side."""
    points = [Vector(p) for p in points]
    if not hasattr(radii, '__len__'):
        radii = [radii] * len(points)
    loops, side = [], None
    for i, p in enumerate(points):
        ahead = (points[min(i + 1, len(points) - 1)] - points[max(i - 1, 0)]).normalized()
        if side is None:
            side = ahead.orthogonal().normalized() if abs(ahead.x) > 0.9 else Vector((1, 0, 0))
        side = (side - ahead * side.dot(ahead)).normalized()
        up = ahead.cross(side)
        loops.append([p + side * q.x * radii[i] + up * q.y * radii[i] * flat for q in oval(1, 1, 0, n, power)])
    return rings(loops)


def shell(surface, us, vs, thick):
    """A curved plate: surface(u, v) gives a place, the plate is thickened inwards along its normal."""
    outer = [[Vector(surface(u, v)) for u in us] for v in vs]
    rows, cols = len(vs), len(us)

    def normal(r, c):
        du = outer[r][min(c + 1, cols - 1)] - outer[r][max(c - 1, 0)]
        dv = outer[min(r + 1, rows - 1)][c] - outer[max(r - 1, 0)][c]
        return du.cross(dv).normalized()

    bm = bmesh.new()
    top = [[bm.verts.new(outer[r][c]) for c in range(cols)] for r in range(rows)]
    low = [[bm.verts.new(outer[r][c] - normal(r, c) * thick) for c in range(cols)] for r in range(rows)]
    for r in range(rows - 1):
        for c in range(cols - 1):
            bm.faces.new([top[r][c], top[r][c + 1], top[r + 1][c + 1], top[r + 1][c]])
            bm.faces.new([low[r][c], low[r + 1][c], low[r + 1][c + 1], low[r][c + 1]])
    for r in range(rows - 1):
        bm.faces.new([top[r][0], top[r + 1][0], low[r + 1][0], low[r][0]])
        bm.faces.new([top[r][-1], low[r][-1], low[r + 1][-1], top[r + 1][-1]])
    for c in range(cols - 1):
        bm.faces.new([top[0][c], low[0][c], low[0][c + 1], top[0][c + 1]])
        bm.faces.new([top[-1][c], top[-1][c + 1], low[-1][c + 1], low[-1][c]])
    return bm


def spread(low, high, n):
    return [low + (high - low) * i / (n - 1) for i in range(n)]


def round_plate(rx, ry, z0, z1, a0, a1, thick, bulge=0.0, n=14, m=6, power=2.0, lean=0.0):
    """A plate wrapped round the body from angle a0 to a1 (degrees, 0 its left, -90 its front) between two heights."""
    def surface(u, v):
        a = math.radians(u)
        t = (v - z0) / (z1 - z0)
        k = 1 + bulge * math.sin(math.pi * t) + lean * t
        c, s = math.cos(a), math.sin(a)
        return (k * rx * math.copysign(abs(c) ** (2 / power), c), k * ry * math.copysign(abs(s) ** (2 / power), s), v)
    return shell(surface, spread(a0, a1, n), spread(z0, z1, m), thick)


# ---- the two courts' materials, baked. A part's material is a slot name; what it looks like is the court's

COURTS = {
    'ivory': {
        'stone': dict(base=(0.78, 0.755, 0.70), vein=(0.36, 0.38, 0.42), edge=(0.95, 0.93, 0.88),
                      dirt=(0.30, 0.25, 0.19), rough=0.34, metal=0.0, scale=1.0),
        'stone2': dict(base=(0.50, 0.53, 0.58), vein=(0.80, 0.80, 0.80), edge=(0.80, 0.82, 0.85),
                       dirt=(0.17, 0.17, 0.18), rough=0.42, metal=0.0, scale=1.6),
        'metal': dict(base=(0.93, 0.66, 0.26), vein=(0.72, 0.44, 0.14), edge=(1.0, 0.86, 0.55),
                      dirt=(0.28, 0.16, 0.05), rough=0.26, metal=1.0, scale=2.0),
        'cloth': dict(base=(0.045, 0.13, 0.42), vein=(0.02, 0.06, 0.24), edge=(0.13, 0.27, 0.62),
                      dirt=(0.01, 0.025, 0.10), rough=0.78, metal=0.0, scale=3.0),
        'glow': (0.30, 0.78, 1.0),
    },
    'ember': {
        'stone': dict(base=(0.052, 0.050, 0.060), vein=(0.55, 0.17, 0.05), edge=(0.24, 0.23, 0.25),
                      dirt=(0.012, 0.010, 0.012), rough=0.24, metal=0.0, scale=1.0),
        'stone2': dict(base=(0.15, 0.135, 0.14), vein=(0.05, 0.045, 0.05), edge=(0.36, 0.33, 0.33),
                       dirt=(0.03, 0.025, 0.027), rough=0.40, metal=0.0, scale=1.6),
        'metal': dict(base=(0.86, 0.36, 0.17), vein=(0.50, 0.17, 0.08), edge=(1.0, 0.64, 0.42),
                      dirt=(0.17, 0.05, 0.025), rough=0.30, metal=1.0, scale=2.0),
        'cloth': dict(base=(0.40, 0.022, 0.030), vein=(0.20, 0.008, 0.015), edge=(0.66, 0.10, 0.08),
                      dirt=(0.09, 0.004, 0.008), rough=0.78, metal=0.0, scale=3.0),
        'glow': (1.0, 0.36, 0.08),
    },
}


class Nodes:
    def __init__(self, material):
        material.use_nodes = True
        self.tree = material.node_tree
        self.tree.nodes.clear()

    def new(self, kind, inputs=None, **props):
        node = self.tree.nodes.new(kind)
        for key, value in props.items():
            setattr(node, key, value)
        for key, value in (inputs or {}).items():
            self.set(node.inputs[key], value)
        return node

    def set(self, socket, value):
        if hasattr(value, 'links'):
            self.tree.links.new(value, socket)
        elif isinstance(value, (tuple, list)) and len(value) == 3 and socket.type == 'RGBA':
            socket.default_value = (*value, 1.0)
        else:
            socket.default_value = value

    def mix(self, factor, a, b, blend='MIX'):
        node = self.tree.nodes.new('ShaderNodeMix')
        node.data_type, node.blend_type, node.clamp_factor = 'RGBA', blend, True
        self.set(node.inputs['Factor'], factor)
        sockets = [s for s in node.inputs if s.type == 'RGBA']
        self.set(sockets[0], a)
        self.set(sockets[1], b)
        return next(s for s in node.outputs if s.type == 'RGBA')

    def math(self, op, a, b=0.0, clamp=False):
        node = self.tree.nodes.new('ShaderNodeMath')
        node.operation, node.use_clamp = op, clamp
        self.set(node.inputs[0], a)
        self.set(node.inputs[1], b)
        return node.outputs[0]

    def ramp(self, value, low, high):
        node = self.new('ShaderNodeMapRange', {'Value': value, 'From Min': low, 'From Max': high}, clamp=True,
                        interpolation_type='SMOOTHSTEP')
        return node.outputs['Result']

    def noise(self, at, scale, detail=6.0, rough=0.55, distortion=0.0):
        return self.new('ShaderNodeTexNoise', {'Vector': at, 'Scale': scale, 'Detail': detail, 'Roughness': rough,
                                               'Distortion': distortion}).outputs[0]


def look(material, court, what, size):
    """Fills a slot's node tree so that its output is one map of the look: base, rough, metal, ao, glow or normal."""
    n = Nodes(material)
    out = n.new('ShaderNodeOutputMaterial')
    glow = material.name.startswith('glow')
    if what == 'normal':
        rounded = n.new('ShaderNodeBevel', {'Radius': 0.012 * size}, samples=8)
        at = n.new('ShaderNodeNewGeometry').outputs['Position']
        rough = n.math('ADD', n.math('MULTIPLY', n.noise(at, 7.0 / size, 5), 0.7),
                       n.math('MULTIPLY', n.noise(at, 42.0 / size, 3), 0.3))
        strength = 0.0 if glow else {'metal': 0.10, 'cloth': 0.20}.get(material.name, 0.22)
        bump = n.new('ShaderNodeBump', {'Strength': strength, 'Distance': 0.03 * size, 'Height': rough,
                                        'Normal': rounded.outputs[0]})
        n.set(out.inputs['Surface'], n.new('ShaderNodeBsdfDiffuse', {'Normal': bump.outputs[0]}).outputs[0])
        return
    if what == 'ao':
        ao = n.new('ShaderNodeAmbientOcclusion', {'Distance': 0.35 * size}, samples=24)
        shade_ = n.math('POWER', ao.outputs['AO'], 1.25)
        n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': shade_}).outputs[0])
        return
    if glow:
        colour = COURTS[court]['glow'] if what in ('base', 'glow') else {'rough': (0.5,) * 3, 'metal': (0.0,) * 3}[what]
        n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': colour}).outputs[0])
        return
    if what == 'glow':
        n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': (0.0, 0.0, 0.0)}).outputs[0])
        return
    if what == 'metal':
        value = COURTS[court][material.name]['metal']
        n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': (value,) * 3}).outputs[0])
        return
    c = COURTS[court][material.name]
    at = n.new('ShaderNodeNewGeometry').outputs['Position']
    k = c['scale'] / size
    # veins: where a wandering noise crosses its middle, thin and broken
    wander = n.noise(at, 1.5 * k, 7, 0.6, 1.4)
    line = n.math('ABSOLUTE', n.math('SUBTRACT', wander, 0.5))
    vein = n.math('SUBTRACT', 1.0, n.ramp(line, 0.002, 0.020), clamp=True)
    vein = n.math('MULTIPLY', vein, n.ramp(n.noise(at, 2.3 * k, 2), 0.42, 0.62))
    cloud = n.ramp(n.noise(at, 0.9 * k, 6, 0.6), 0.35, 0.7)
    grime = n.noise(at, 9.0 / size, 5)
    ao = n.new('ShaderNodeAmbientOcclusion', {'Distance': 0.16 * size}, samples=16).outputs['AO']
    cavity = n.math('SUBTRACT', 1.0, n.ramp(n.math('ADD', ao, n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.5), 0.5)),
                                            0.30, 0.86), clamp=True)
    flat = n.new('ShaderNodeNewGeometry').outputs['Normal']
    round_ = n.new('ShaderNodeBevel', {'Radius': 0.022 * size}, samples=8).outputs[0]
    dot = n.new('ShaderNodeVectorMath', {0: flat, 1: round_}, operation='DOT_PRODUCT').outputs['Value']
    edge = n.math('SUBTRACT', 1.0, n.ramp(n.math('ADD', dot, n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.5), 0.25)),
                                          0.80, 0.985), clamp=True)
    edge = n.math('MULTIPLY', edge, n.ramp(ao, 0.45, 0.8))
    if what == 'rough':
        value = n.math('ADD', c['rough'], n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.45), 0.34))
        value = n.math('ADD', value, n.math('MULTIPLY', cavity, 0.35))
        value = n.math('SUBTRACT', value, n.math('MULTIPLY', edge, 0.10), clamp=True)
        n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': value}).outputs[0])
        return
    base = n.mix(n.math('MULTIPLY', cloud, 0.45), c['base'], tuple(0.72 * v for v in c['base']))
    base = n.mix(n.math('MULTIPLY', vein, 0.85 if material.name.startswith('stone') else 0.4), base, c['vein'])
    base = n.mix(n.math('MULTIPLY', edge, 0.75), base, c['edge'])
    base = n.mix(n.math('MULTIPLY', cavity, 0.80), base, c['dirt'])
    n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': base}).outputs[0])


def unwrap(obj, margin=0.004, angle=62):
    select([obj])
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(angle_limit=math.radians(angle), island_margin=margin, area_weight=0.0,
                             correct_aspect=True, scale_to_bounds=False)
    bpy.ops.object.mode_set(mode='OBJECT')


def bake(obj, court, what, res, size, samples=8):
    """One map as float RGB rows, foot first. size: how big the model is next to a man, for the wear's scale."""
    scene = bpy.context.scene
    image = bpy.data.images.new('bake', res, res, float_buffer=True, is_data=True)
    for material in {s.material for s in obj.material_slots}:
        look(material, court, what, size)
        node = material.node_tree.nodes.new('ShaderNodeTexImage')
        node.image = image
        material.node_tree.nodes.active = node
    select([obj])
    # the bevel and occlusion nodes have the card compile a kernel of its own first, minutes of it; the processor has none
    device, scene.cycles.device = scene.cycles.device, 'CPU'
    scene.cycles.samples = samples
    scene.cycles.use_denoising = False
    scene.render.bake.margin = max(4, res // 128)
    scene.render.bake.use_clear = True
    if what == 'normal':
        bpy.ops.object.bake(type='NORMAL', normal_space='TANGENT')
    else:
        bpy.ops.object.bake(type='EMIT')
    scene.cycles.device = device
    pixels = np.empty(res * res * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    return pixels.reshape(res, res, 4)[:, :, :3]


def srgb(x):
    x = np.clip(x, 0, 1)
    return np.where(x <= 0.0031308, x * 12.92, 1.055 * np.power(x, 1 / 2.4) - 0.055)


def keep(pixels, path, is_colour):
    res = pixels.shape[0]
    image = bpy.data.images.new(os.path.basename(path)[:-4], res, res, is_data=not is_colour)
    rows = srgb(pixels) if is_colour else np.clip(pixels, 0, 1)
    full = np.ones((res, res, 4), dtype=np.float32)
    full[:, :, :3] = rows
    image.pixels.foreach_set(full.ravel())
    image.filepath_raw = path
    image.file_format = 'PNG'
    image.save()
    return image


def bake_all(obj, name, folder, res=1024, size=1.0, courts=('ivory', 'ember')):
    """The maps of a model for both courts; the normals and the packed occlusion, roughness and metal are shared."""
    os.makedirs(folder, exist_ok=True)
    maps = {'normal': keep(bake(obj, courts[0], 'normal', res, size, 16), f'{folder}/{name}_normal.png', False)}
    ao = bake(obj, courts[0], 'ao', res, size, 24)
    rough = bake(obj, courts[0], 'rough', res, size, 8)
    metal = bake(obj, courts[0], 'metal', res, size, 1)
    orm = np.stack([ao[:, :, 0], rough[:, :, 0], metal[:, :, 0]], axis=2)
    maps['orm'] = keep(orm, f'{folder}/{name}_orm.png', False)
    for court in courts:
        base = bake(obj, court, 'base', res, size, 8) * (0.45 + 0.55 * ao)
        maps[court] = keep(base, f'{folder}/{name}_{court}.png', True)
        maps[court + '_glow'] = keep(bake(obj, court, 'glow', res // 2, size, 1), f'{folder}/{name}_{court}_glow.png', True)
    return maps


def finished(name, maps, court, glow=3.0):
    """The material a game reads: the baked maps on a plain principled surface."""
    material = bpy.data.materials.new(name)
    n = Nodes(material)
    out = n.new('ShaderNodeOutputMaterial')
    bsdf = n.new('ShaderNodeBsdfPrincipled')
    n.set(out.inputs['Surface'], bsdf.outputs[0])

    def image(which, colour):
        node = n.new('ShaderNodeTexImage', image=maps[which])
        node.image.colorspace_settings.name = 'sRGB' if colour else 'Non-Color'
        return node.outputs['Color']

    n.set(bsdf.inputs['Base Color'], image(court, True))
    split = n.new('ShaderNodeSeparateColor', {'Color': image('orm', False)})
    n.set(bsdf.inputs['Roughness'], split.outputs['Green'])
    n.set(bsdf.inputs['Metallic'], split.outputs['Blue'])
    n.set(bsdf.inputs['Normal'], n.new('ShaderNodeNormalMap', {'Color': image('normal', False)}).outputs[0])
    n.set(bsdf.inputs['Emission Color'], image(court + '_glow', True))
    bsdf.inputs['Emission Strength'].default_value = glow
    return material


def dress(obj, material):
    obj.data.materials.clear()
    obj.data.materials.append(material)
    obj.data.polygons.foreach_set('material_index', [0] * len(obj.data.polygons))


# ---- rigs and clips

def rig(name, bones):
    """bones: name -> (head, tail, parent or None), upright ones rolled so that their axes are the body's."""
    data = bpy.data.armatures.new(name)
    obj = bpy.data.objects.new(name, data)
    bpy.context.scene.collection.objects.link(obj)
    select([obj])
    bpy.ops.object.mode_set(mode='EDIT')
    for bone, (head, tail, parent) in bones.items():
        edit = data.edit_bones.new(bone)
        edit.head, edit.tail = Vector(head), Vector(tail)
        edit.align_roll(Vector((0, -1, 0)) if abs((edit.tail - edit.head).normalized().y) < 0.9 else Vector((0, 0, 1)))
        if parent:
            edit.parent = data.edit_bones[parent]
    bpy.ops.object.mode_set(mode='OBJECT')
    for bone in obj.pose.bones:
        bone.rotation_mode = 'QUATERNION'
    return obj


def bind(mesh, armature):
    mesh.parent = armature
    mod = mesh.modifiers.new('armature', 'ARMATURE')
    mod.object = armature


def euler(lean, turn=0.0, roll=0.0):
    """A turn in the body's own axes, degrees: lean forward, then roll to the left, then turn to the left."""
    return Quaternion((0, 0, 1), math.radians(turn)) @ Quaternion((0, 1, 0), math.radians(roll)) \
        @ Quaternion((1, 0, 0), math.radians(lean))


def hermite(times, values, t):
    """A curve through keys that never overshoots them: it rests where the keys turn back."""
    times = np.asarray(times, float)
    values = np.asarray(values, float)
    if len(times) == 1 or t <= times[0]:
        return values[0]
    if t >= times[-1]:
        return values[-1]
    i = int(np.searchsorted(times, t, side='right') - 1)
    h = np.diff(times)
    d = np.diff(values, axis=0) / h[:, None]

    def slope(k):
        if k == 0 or k == len(times) - 1:
            return np.zeros(values.shape[1])
        a, b = d[k - 1], d[k]
        w1, w2 = 2 * h[k] + h[k - 1], h[k] + 2 * h[k - 1]
        with np.errstate(divide='ignore', invalid='ignore'):
            m = (w1 + w2) / (w1 / a + w2 / b)
        return np.where(a * b > 0, m, 0.0)

    s = (t - times[i]) / h[i]
    m0, m1 = slope(i) * h[i], slope(i + 1) * h[i]
    return ((2 * s ** 3 - 3 * s ** 2 + 1) * values[i] + (s ** 3 - 2 * s ** 2 + s) * m0
            + (-2 * s ** 3 + 3 * s ** 2) * values[i + 1] + (s ** 3 - s ** 2) * m1)


class Track:
    """Keys of one control. Turns are kept as quaternions on one side, so a curve through them is a turn."""

    def __init__(self, turning):
        self.turning, self.times, self.values = turning, [], []

    def key(self, t, value):
        if self.turning:
            q = value if isinstance(value, Quaternion) else euler(*value)
            if self.values and Quaternion(self.values[-1]).dot(q) < 0:
                q = -q
            value = tuple(q)
        self.times.append(t)
        self.values.append(tuple(value))

    def at(self, t):
        v = hermite(self.times, self.values, t)
        return Quaternion(v).normalized() if self.turning else Vector(v)


class Clip:
    """Keyed controls of a body, by time in seconds. A control not keyed keeps the stance's value."""

    def __init__(self, name, seconds, loop=False):
        self.name, self.seconds, self.loop = name, seconds, loop
        self.tracks = {}
        self.layers = []

    def key(self, t, **controls):
        for control, value in controls.items():
            turning = control.endswith('_r')
            if control not in self.tracks:
                self.tracks[control] = Track(turning)
            self.tracks[control].key(t, value)
        return self

    def layer(self, function):
        """function(t, controls) changes the controls in place after the keys have been read."""
        self.layers.append(function)
        return self

    def at(self, t, stance):
        controls = {k: (v.copy() if hasattr(v, 'copy') else v) for k, v in stance.items()}
        for control, track in self.tracks.items():
            controls[control] = track.at(t)
        for function in self.layers:
            function(t, controls)
        return controls


def solve_limb(top, target, upper, lower, pole):
    """Where a limb's middle joint goes, bent towards pole. The target is brought in reach."""
    reach = target - top
    distance = max(1e-4, min(reach.length, (upper + lower) * 0.9995))
    ahead = reach.normalized()
    target = top + ahead * distance
    along = (upper ** 2 - lower ** 2 + distance ** 2) / (2 * distance)
    out = math.sqrt(max(0.0, upper ** 2 - along ** 2))
    side = pole - top
    side = side - ahead * side.dot(ahead)
    side = side.normalized() if side.length > 1e-5 else ahead.orthogonal().normalized()
    return top + ahead * along + side * out, target


def aim(rest_dir, rest_up, new_dir, new_up):
    """The turn that takes one pair of axes to another."""
    def frame(d, u):
        d = d.normalized()
        s = d.cross(u)
        s = s.normalized() if s.length > 1e-5 else d.orthogonal().normalized()
        return Matrix((d, s, s.cross(d))).transposed()
    return (frame(new_dir, new_up) @ frame(rest_dir, rest_up).transposed()).to_quaternion()


class Swing:
    """A bone that lags behind what it hangs from: a point on a spring, stepped along with the clip."""

    def __init__(self, bone, stiff=90.0, damp=9.0, gravity=0.0, limit=50.0):
        self.bone, self.stiff, self.damp, self.gravity, self.limit = bone, stiff, damp, gravity, limit


def write_clip(armature, clip, pose_of, swings=()):
    """Samples a clip at every frame and writes it as an action on a track of its own.

    pose_of(controls) gives the bones' turns from rest in the body's axes and the places they are moved by:
    {bone: (Quaternion, Vector or None)}; a bone left out follows its parent.
    """
    frames = int(round(clip.seconds * FPS))
    bones = [b for b in armature.data.bones]
    rest = {b.name: b.matrix_local.copy() for b in bones}
    rest_turn = {b.name: rest[b.name].to_quaternion() for b in bones}
    basis_turn = {b.name: np.empty((frames + 1, 4)) for b in bones}
    basis_place = {b.name: np.empty((frames + 1, 3)) for b in bones}
    state = {}
    warm = frames if clip.loop else 0
    for step in range(-warm, frames + 1):
        frame = step % frames if clip.loop and frames else max(step, 0)
        pose = pose_of(frame / FPS)
        turns, places = {}, {}
        for bone in bones:
            name, parent = bone.name, bone.parent
            own, moved = pose.get(name, (Quaternion(), None))
            up = turns[parent.name] if parent else Quaternion()
            origin = rest[name].translation
            if parent:
                here = places[parent.name] + up @ (origin - rest[parent.name].translation)
            else:
                here = origin.copy()
            if moved is not None:
                here = here + up @ moved
            turn = up @ own
            swing = next((s for s in swings if s.bone == name), None)
            if swing is not None:
                reach = Vector(bone.tail_local) - origin
                want = here + turn @ reach
                point, speed = state.get(name, (want.copy(), Vector()))
                for _ in range(4):
                    dt = 1 / FPS / 4
                    pull = (want - point) * swing.stiff - speed * swing.damp + Vector((0, 0, -swing.gravity))
                    speed = speed + pull * dt
                    point = point + speed * dt
                way = point - here
                bend = (turn @ reach).rotation_difference(way)
                if math.degrees(bend.angle) > swing.limit:
                    bend = Quaternion(bend.axis, math.radians(swing.limit))
                turn = bend @ turn
                state[name] = (here + turn @ reach, speed)
            turns[name], places[name] = turn, here
            if step >= 0:
                # what the bone adds to its rest under its parent, in its own axes
                q = rest_turn[name].inverted() @ (up.inverted() @ turn) @ rest_turn[name]
                shift = rest_turn[name].inverted() @ moved if moved is not None else Vector()
                basis_turn[name][step] = q
                basis_place[name][step] = shift
    action = bpy.data.actions.new(clip.name)
    armature.animation_data_create()
    armature.animation_data.action = action
    pose_bones = armature.pose.bones
    # one key through Blender makes the action's slot and bag; the curves are then filled directly
    pose_bones[0].keyframe_insert('rotation_quaternion', frame=0)
    bag = action.layers[0].strips[0].channelbags[0]
    for curve in list(bag.fcurves):
        bag.fcurves.remove(curve)
    times = np.arange(frames + 1, dtype=float)
    for bone in bones:
        q = basis_turn[bone.name]
        for i in range(1, len(q)):
            if np.dot(q[i], q[i - 1]) < 0:
                q[i] = -q[i]
        channels = [('rotation_quaternion', q)]
        if np.abs(basis_place[bone.name]).max() > 1e-6 or bone.parent is None:
            channels.append(('location', basis_place[bone.name]))
        for path, rows in channels:
            for i in range(rows.shape[1]):
                curve = bag.fcurves.new(f'pose.bones["{bone.name}"].{path}', index=i, group_name=bone.name)
                curve.keyframe_points.add(frames + 1)
                points = np.empty((frames + 1) * 2)
                points[0::2], points[1::2] = times, rows[:, i]
                curve.keyframe_points.foreach_set('co', points)
                curve.keyframe_points.foreach_set('interpolation', [1] * (frames + 1))
                curve.update()
    track = armature.animation_data.nla_tracks.new()
    track.name = clip.name
    track.strips.new(clip.name, 0, action)
    track.mute = True
    armature.animation_data.action = None
    return action


def rest_pose(armature):
    armature.animation_data.action = None
    for bone in armature.pose.bones:
        bone.rotation_quaternion = Quaternion()
        bone.location = Vector()


# ---- previews and export

def studio(ground=True):
    scene = bpy.context.scene
    world = bpy.data.worlds.new('studio')
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes['Background'].inputs[0].default_value = (0.42, 0.50, 0.62, 1)
    world.node_tree.nodes['Background'].inputs[1].default_value = 0.65
    for name, at, power, size, colour in (('key', (-4, -6, 7), 900, 2.5, (1, 0.93, 0.82)),
                                          ('rim', (5, 5, 5), 700, 2.0, (0.7, 0.85, 1)),
                                          ('fill', (6, -5, 2), 160, 4.0, (1, 1, 1))):
        light = bpy.data.lights.new(name, 'AREA')
        light.energy, light.size, light.color = power, size, colour
        obj = bpy.data.objects.new(name, light)
        obj.location = at
        obj.rotation_euler = (Vector((0, 0, 1.2)) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
        scene.collection.objects.link(obj)
    if ground:
        bm = box(40, 40, 0.1)
        mesh = bpy.data.meshes.new('ground')
        bm.to_mesh(mesh)
        bm.free()
        obj = bpy.data.objects.new('ground', mesh)
        obj.location.z = -0.1
        material = bpy.data.materials.new('ground')
        material.use_nodes = True
        material.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (0.16, 0.16, 0.18, 1)
        material.node_tree.nodes['Principled BSDF'].inputs['Roughness'].default_value = 0.6
        mesh.materials.append(material)
        scene.collection.objects.link(obj)
    camera = bpy.data.objects.new('camera', bpy.data.cameras.new('camera'))
    scene.collection.objects.link(camera)
    scene.camera = camera
    return camera


def shoot(path, at, target, lens=50, res=(480, 640), samples=32, fast=False):
    scene = bpy.context.scene
    camera = scene.camera
    camera.location = at
    camera.data.lens = lens
    camera.rotation_euler = (Vector(target) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    scene.render.engine = 'BLENDER_WORKBENCH' if fast else 'CYCLES'
    if fast:
        scene.display.shading.light = 'STUDIO'
        scene.display.shading.color_type = 'MATERIAL'
        scene.display.shading.show_cavity = True
        scene.display.shading.show_shadows = True
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    scene.render.resolution_x, scene.render.resolution_y = res
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)


def export(path, objects):
    for obj in objects:
        if obj.type == 'ARMATURE':
            rest_pose(obj)
            obj.animation_data.use_nla = True
            for track in obj.animation_data.nla_tracks:
                track.mute = False
    select(objects)
    bpy.ops.export_scene.gltf(
        filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
        export_animations=True, export_animation_mode='NLA_TRACKS', export_force_sampling=False,
        export_optimize_animation_size=True, export_skins=True, export_def_bones=False, export_leaf_bone=False,
        export_extras=False, export_materials='EXPORT', export_image_format='AUTO', export_texcoords=True,
        export_normals=True, export_tangents=False, export_unused_images=False)
