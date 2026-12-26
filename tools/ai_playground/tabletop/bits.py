"""The small things that fly about, four of a kind side by side, photographed from the front with the lamp's light on them.

blender -b -P bits.py -- <textures/fx folder>
"""
import math
import os
import random
import sys

import bmesh
import bpy
from mathutils import Matrix, Vector

SIZE = 128


def clean():
    for thing in list(bpy.data.objects):
        bpy.data.objects.remove(thing)
    for mesh in list(bpy.data.meshes):
        bpy.data.meshes.remove(mesh)


def paint(name, colour, rough=0.5, metal=0.0, soft=0.0):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    shader = material.node_tree.nodes['Principled BSDF']
    shader.inputs['Base Color'].default_value = (*[c ** 2.2 for c in colour], 1)
    shader.inputs['Roughness'].default_value = rough
    shader.inputs['Metallic'].default_value = metal
    if soft:
        shader.inputs['Subsurface Weight'].default_value = soft
        shader.inputs['Subsurface Radius'].default_value = (0.3, 0.25, 0.2)
    return material


def thing(bm, material, at, turned=(0, 0, 0), smooth=False):
    mesh = bpy.data.meshes.new('bit')
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new('bit', mesh)
    bpy.context.collection.objects.link(obj)
    obj.data.materials.append(material)
    obj.matrix_world = Matrix.Translation((at, 0, 0)) @ Matrix.Rotation(turned[2], 4, 'Z') @ Matrix.Rotation(turned[1], 4, 'Y') @ Matrix.Rotation(turned[0], 4, 'X')
    for face in mesh.polygons:
        face.use_smooth = smooth
    return obj


def bevelled(obj, wide, segments=2):
    modifier = obj.modifiers.new('bevel', 'BEVEL')
    modifier.width = wide
    modifier.segments = segments
    return obj


def ring(outline, thick):
    """A flat piece, its outline (and a hole's) in x and z."""
    bm = bmesh.new()
    loops = []
    for y in (-thick / 2, thick / 2):
        loops.append([[bm.verts.new((x, y, z)) for x, z in line] for line in outline])
    outer, inner = 0, 1
    count = len(outline[0])
    for i in range(count):
        j = (i + 1) % count
        bm.faces.new((loops[0][outer][i], loops[0][outer][j], loops[0][inner][j], loops[0][inner][i]))
        bm.faces.new((loops[1][outer][j], loops[1][outer][i], loops[1][inner][i], loops[1][inner][j]))
        bm.faces.new((loops[0][outer][j], loops[0][outer][i], loops[1][outer][i], loops[1][outer][j]))
        bm.faces.new((loops[0][inner][i], loops[0][inner][j], loops[1][inner][j], loops[1][inner][i]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return bm


def gear(teeth, radius, hole):
    outer, inner = [], []
    for i in range(teeth):
        for part, r in ((0.0, 0.8), (0.22, 0.8), (0.32, 1.0), (0.68, 1.0), (0.78, 0.8)):
            a = math.tau * (i + part) / teeth
            outer.append((radius * r * math.cos(a), radius * r * math.sin(a)))
            inner.append((hole * math.cos(a), hole * math.sin(a)))
    return ring((outer, inner), 0.14)


def round_ring(radius, hole, thick):
    outer = [(radius * math.cos(math.tau * i / 40), radius * math.sin(math.tau * i / 40)) for i in range(40)]
    return ring((outer, [(x * hole / radius, z * hole / radius) for x, z in outer]), thick)


def wire(points, thick):
    bm = bmesh.new()
    rows = []
    for i, p in enumerate(points):
        along = (points[min(i + 1, len(points) - 1)] - points[max(i - 1, 0)]).normalized()
        side = along.cross(Vector((0.3, 1, 0.2))).normalized()
        up = along.cross(side)
        rows.append([bm.verts.new(p + thick * (math.cos(math.tau * k / 8) * side + math.sin(math.tau * k / 8) * up)) for k in range(8)])
    for a, b in zip(rows, rows[1:]):
        for k in range(8):
            bm.faces.new((a[k], a[(k + 1) % 8], b[(k + 1) % 8], b[k]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return bm


def tin(at):
    brass, steel = paint('brass', (0.93, 0.70, 0.28), 0.25, 1), paint('steel', (0.80, 0.82, 0.86), 0.25, 1)
    bevelled(thing(gear(9, 0.40, 0.11), brass, at(0), (0.5, 0.35, 0.3)), 0.015)
    spring = [Vector((0.17 * math.cos(t * math.tau * 5.5), 0.17 * math.sin(t * math.tau * 5.5), 0.8 * t - 0.4)) for t in [i / 160 for i in range(161)]]
    thing(wire(spring, 0.035), steel, at(1), (0.25, 0.6, 0), True)
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, segments=24, radius1=0.075, radius2=0.075, depth=0.62, matrix=Matrix.Translation((0, 0, -0.08)))
    bmesh.ops.create_cone(bm, cap_ends=True, segments=24, radius1=0.19, radius2=0.17, depth=0.12, matrix=Matrix.Translation((0, 0, 0.28)))
    bevelled(thing(bm, brass, at(2), (0.3, -0.8, 0)), 0.012)
    bevelled(thing(round_ring(0.36, 0.15, 0.09), steel, at(3), (0.7, 0, 0.5)), 0.02)


def chip(at):
    """Corners of painted building blocks, and the bare wood of them."""
    rng = random.Random(4)
    for i, colour in enumerate(((0.86, 0.20, 0.15), (0.93, 0.72, 0.18), (0.16, 0.36, 0.72), (0.84, 0.66, 0.44))):
        bm = bmesh.new()
        bmesh.ops.create_cube(bm, size=0.56)
        # a corner is broken off
        cut = Vector((1, -0.8, 0.9 + 0.3 * i)).normalized()
        got = bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], plane_co=cut * (0.10 + 0.03 * i), plane_no=cut, clear_outer=True)
        edges = [e for e in got['geom_cut'] if isinstance(e, bmesh.types.BMEdge)]
        face = bmesh.ops.contextual_create(bm, geom=edges)['faces']
        for vert in bm.verts:
            vert.co.x *= 1.0 + 0.35 * (i % 2)
        for f in face:
            f.material_index = 1
        obj = thing(bm, paint('painted', colour, 0.35), at(i), (0.6 * rng.random(), 0.6 + rng.random(), rng.random()))
        obj.data.materials.append(paint('wood', (0.88, 0.70, 0.46), 0.8))
        bevelled(obj, 0.02)


def fluff(at):
    """Stuffing that comes out."""
    rng = random.Random(7)
    white = paint('cotton', (0.97, 0.94, 0.88), 0.95, 0, 0.35)
    for i in range(4):
        balls = bpy.data.metaballs.new('fluff')
        balls.resolution = balls.render_resolution = 0.025
        obj = bpy.data.objects.new(f'fluff{i}', balls)
        bpy.context.collection.objects.link(obj)
        obj.location = (at(i), 0, 0)
        for k in range(9 + 2 * i):
            ball = balls.elements.new()
            a, r = rng.random() * math.tau, 0.26 * rng.random() ** 0.5
            ball.co = (r * math.cos(a), 0.12 * (rng.random() - 0.5), r * math.sin(a) * 0.8)
            ball.radius = 0.12 + 0.13 * rng.random()
        balls.materials.append(white)
        bpy.context.view_layer.update()
        mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(bpy.context.evaluated_depsgraph_get()))
        bpy.data.objects.remove(obj)
        bm = bmesh.new()
        bm.from_mesh(mesh)
        for vert in bm.verts:
            p = vert.co * 11
            vert.co += vert.co.normalized() * 0.022 * (math.sin(p.x * 2 + i) * math.sin(p.z * 2.3) + 0.7 * math.sin(p.x * 5.1 + p.z * 4.3))
        thing(bm, white, at(i), (0, 0, 0), True)


def crumb(at):
    """Cheese, and what else a mouse has in its pockets."""
    rng = random.Random(2)
    cheese = paint('cheese', (0.98, 0.78, 0.28), 0.5, 0, 0.2)
    for i in range(3):
        bm = bmesh.new()
        bmesh.ops.create_cone(bm, cap_ends=True, segments=3 + i, radius1=0.40 - 0.05 * i, radius2=0.36 - 0.08 * i, depth=0.36)
        obj = thing(bm, cheese, at(i), (1.0 + 0.4 * i, 0.3, 0.7 * i))
        for k in range(4):
            ball = bmesh.new()
            bmesh.ops.create_uvsphere(ball, u_segments=20, v_segments=12, radius=0.05 + 0.06 * rng.random())
            hole = thing(ball, cheese, 0)
            a = rng.random() * math.tau
            hole.location = obj.location + Vector((0.24 * math.cos(a), -0.25 + 0.1 * rng.random(), 0.22 * math.sin(a)))
            hole.hide_render = True
            modifier = obj.modifiers.new('hole', 'BOOLEAN')
            modifier.operation, modifier.object = 'DIFFERENCE', hole
        bevelled(obj, 0.02, 2)
    outer = [(0.36 * math.cos(math.tau * i / 40), 0.36 * math.sin(math.tau * i / 40)) for i in range(40)]
    button = thing(ring((outer, [(0.02 * x, 0.02 * z) for x, z in outer]), 0.10), paint('button', (0.25, 0.62, 0.66), 0.25), at(3), (0.35, 0.2, 0))
    for x, z in ((0.1, 0.1), (-0.1, 0.1), (0.1, -0.1), (-0.1, -0.1)):
        ball = bmesh.new()
        bmesh.ops.create_cone(ball, cap_ends=True, segments=16, radius1=0.045, radius2=0.045, depth=0.5, matrix=Matrix.Rotation(math.pi / 2, 4, 'X'))
        hole = thing(ball, cheese, 0)
        hole.matrix_world = button.matrix_world @ Matrix.Translation((x, 0, z))
        hole.hide_render = True
        modifier = button.modifiers.new('hole', 'BOOLEAN')
        modifier.operation, modifier.object = 'DIFFERENCE', hole
    bevelled(button, 0.02)


def photograph(path):
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.samples = 64
    scene.cycles.use_denoising = True
    scene.render.film_transparent = True
    scene.render.resolution_x, scene.render.resolution_y = 4 * SIZE, SIZE
    scene.render.image_settings.file_format, scene.render.image_settings.color_mode = 'PNG', 'RGBA'
    scene.view_settings.view_transform = 'Standard'
    camera = bpy.data.objects.new('eye', bpy.data.cameras.new('eye'))
    camera.data.type, camera.data.ortho_scale = 'ORTHO', 4
    camera.location, camera.rotation_euler = (2, -6, 0), (math.pi / 2, 0, 0)
    bpy.context.collection.objects.link(camera)
    scene.camera = camera
    for at, strength, colour, wide in (((-3, -5, 5), 460, (1, 0.86, 0.66), 2), ((7, -4, 2), 170, (0.6, 0.75, 1), 3), ((2, 4, 5), 260, (1, 0.9, 0.8), 2)):
        lamp = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'AREA'))
        lamp.data.energy, lamp.data.color, lamp.data.size = strength, colour, wide
        lamp.location = at
        lamp.rotation_euler = (Vector((2, 0, 0)) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
        bpy.context.collection.objects.link(lamp)
    world = scene.world or bpy.data.worlds.new('world')
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes['Background'].inputs[0].default_value = (0.30, 0.30, 0.36, 1)
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)


folder = sys.argv[sys.argv.index('--') + 1]
os.makedirs(folder, exist_ok=True)
for kind in (tin, chip, fluff, crumb):
    clean()
    kind(lambda i: i + 0.5)
    photograph(os.path.join(folder, kind.__name__ + '.png'))
