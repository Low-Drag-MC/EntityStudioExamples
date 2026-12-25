"""blender -b --factory-startup --python light.py -- <assets folder>: how light falls in the nursery.

Builds the room as the game does (dev/PropAssets.board has the same places) and writes textures/thing/light.png, 26 by 15.4 blocks of
floor at 64 texels a block, the wall at its top: red is how much of the lamp a place sees, green how much of the moon through
the window, blue how open it is; and light_wall.png, 26 by 9.18 blocks of wall at 40 texels, the same without the moon."""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
import numpy as np
from mathutils import Matrix, Vector

import kit
import moves
import pieces
import room
import things

assets = os.path.abspath(sys.argv[sys.argv.index('--') + 1])
kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/tabletop'))
WALL = -7.4
LAMP = (-11.2, 8.0, 3.0)
MOON = (-0.30, -0.55, 0.78)
# x and z on the board, how high, how far turned to the left, how large
PLACES = [('teddy', -10.9, -5.4, 0, -135, 1), ('chest', -11.0, -1.4, 0, -90, 1), ('lamp', -11.2, 3.0, 0, 180, 1), ('tree', 10.6, -4.7, 0, 0, 0.86), ('gifts', 11.2, -2.3, 0, 195, 1),
          ('cushion', 11.1, 1.9, 0, 0, 1), ('yarn', 10.1, 5.1, 0, 180, 1), ('window', -1.3, WALL, 0, 180, 1), ('pictures', 5.5, WALL, 3.1, 180, 1), ('block', -10.5, 6.0, 0, 200, 0.9)]
PLACES += [('burrow' if i == 7 else 'skirting', -11.7 + 2.6 * i, WALL, 0, 180, 1) for i in range(10)]
MODELS = {**things.ALL, **room.ALL}


def placed(obj, x, z, y=0.0, turn=0.0, k=1.0):
    """The board's x to the right, z to who looks and y up are Blender's -x, y and z."""
    obj.data.transform(Matrix.Translation((-x, z, y)) @ Matrix.Rotation(math.radians(turn), 4, 'Z') @ Matrix.Scale(k, 4))


def built():
    made = {}
    for i, (name, x, z, y, turn, k) in enumerate(PLACES):
        p = pieces.Built(1)
        MODELS[name](p)
        for objs in p.pieces:
            for obj in objs:
                stuff = obj.data.materials[0].name
                if stuff in ('night', 'shade', 'flame'):
                    bpy.data.objects.remove(obj)
                    continue
                placed(obj, x, z, y, turn, k)
                made.setdefault(name, []).append(obj)
    parts = kit.Parts()
    moves.figure('cat').module.model(parts)
    for obj in parts.objects:
        placed(obj, 11.1, 1.9, 0, 180)
    made['cat'] = parts.objects
    # the wall with its opening, dark outside
    low, high = room.GAP
    left, right, top = -1.3 - 2.1, -1.3 + 2.1, 20
    for x0, x1, y0, y1 in ((-30, left, 0, top), (right, 30, 0, top), (left, right, 0, low), (left, right, high, top)):
        bm = kit.put(kit.box(x1 - x0, 0.02, y1 - y0), (-(x0 + x1) / 2, WALL - 0.03, y0))
        mesh = bpy.data.meshes.new('wall')
        bm.to_mesh(mesh)
        obj = bpy.data.objects.new('wall', mesh)
        bpy.context.scene.collection.objects.link(obj)
        made.setdefault('wall', []).append(obj)
    return made


def sheet(name, corners):
    """corners: where the picture's left foot, right foot, right head and left head lie."""
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(corners, [], [(0, 1, 2, 3)])
    layer = mesh.uv_layers.new(name='UVMap')
    for i, uv in enumerate(((0, 0), (1, 0), (1, 1), (0, 1))):
        layer.data[i].uv = uv
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    n = material.node_tree
    n.nodes.clear()
    out, bsdf, image = n.nodes.new('ShaderNodeOutputMaterial'), n.nodes.new('ShaderNodeBsdfDiffuse'), n.nodes.new('ShaderNodeTexImage')
    bsdf.inputs['Color'].default_value = (1, 1, 1, 1)
    n.links.new(bsdf.outputs[0], out.inputs['Surface'])
    n.nodes.active = image
    mesh.materials.append(material)
    return obj


def baked(obj, wide, high, kind, samples):
    scene = bpy.context.scene
    image = bpy.data.images.new('bake', wide, high, float_buffer=True, is_data=True)
    obj.data.materials[0].node_tree.nodes.active.image = image
    kit.select([obj])
    scene.cycles.samples, scene.cycles.use_denoising = samples, False
    bake = scene.render.bake
    bake.use_clear, bake.margin = True, 0
    if kind == 'AO':
        scene.world.light_settings.distance = 1.6
        bpy.ops.object.bake(type='AO')
    else:
        bake.use_pass_direct, bake.use_pass_indirect, bake.use_pass_color = True, False, False
        bpy.ops.object.bake(type='DIFFUSE', pass_filter={'DIRECT'})
    pixels = np.empty(wide * high * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    return pixels.reshape(high, wide, 4)[:, :, 0]


kit.fresh()
scene = bpy.context.scene
scene.world = bpy.data.worlds.new('w')
scene.world.color = (0, 0, 0)
scene.cycles.device = 'CPU'
made = built()
everything = [o for objs in made.values() for o in objs]
floor = sheet('floor', [(13, 7.7, 0), (-13, 7.7, 0), (-13, -7.7, 0), (13, -7.7, 0)])
wall = sheet('sheet', [(13, WALL, 0), (-13, WALL, 0), (-13, WALL, 9.18), (13, WALL, 9.18)])
floor.data.flip_normals() if floor.data.polygons[0].normal.z < 0 else None
wall.data.flip_normals() if wall.data.polygons[0].normal.y < 0 else None
lamp = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'POINT'))
lamp.data.energy, lamp.data.shadow_soft_size = 1000, 0.55
lamp.location = (-LAMP[0], LAMP[2], LAMP[1])
moon = bpy.data.objects.new('moon', bpy.data.lights.new('moon', 'SUN'))
moon.data.energy, moon.data.angle = 1, math.radians(1.6)
moon.rotation_mode = 'QUATERNION'
moon.rotation_quaternion = Vector((-MOON[0], MOON[2], MOON[1])).to_track_quat('-Z', 'Y')
for light in (lamp, moon):
    scene.collection.objects.link(light)


def seen(obj, wide, high, light, hidden, samples=96):
    """How much of a light each place sees: with all there, by what it would get with nothing there."""
    for other in (lamp, moon):
        other.hide_render = other is not light
    out = []
    for empty in (False, True):
        for o in everything:
            o.hide_render = empty or o in hidden
        out.append(baked(obj, wide, high, 'light', samples))
    return np.clip(out[0] / np.maximum(out[1], 1e-6), 0, 1)


for obj, wide, high, path, moonlit in ((floor, 1664, 986, 'light', True), (wall, 1040, 367, 'light_wall', False)):
    other = wall if obj is floor else floor
    other.hide_render = True
    obj.hide_render = False
    behind = made['wall'] if obj is wall else []
    red = seen(obj, wide, high, lamp, made['wall'])
    green = seen(obj, wide, high, moon, []) if moonlit else np.zeros_like(red)
    for light in (lamp, moon):
        light.hide_render = True
    for o in everything:
        o.hide_render = o in behind
    blue = baked(obj, wide, high, 'AO', 96)
    print('LOOK', path, 'lamp', red.mean(), 'moon', green.mean(), 'open', blue.mean())
    kit.png(f'{assets}/textures/thing/{path}.png', (np.dstack([red, green, blue])[::-1] * 255 + 0.5).astype(np.uint8))
