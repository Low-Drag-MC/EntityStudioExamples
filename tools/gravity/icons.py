"""blender -b --factory-startup --python icons.py -- <assets folder>: the guns and the General's head as the interface shows them."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
from mathutils import Matrix, Vector

import kit

assets = sys.argv[sys.argv.index('--') + 1]
GLOWS = {'pulse': (0.10, 0.76, 1.0), 'orb': (0.16, 0.86, 0.10), 'tether': (1.0, 0.52, 0.06)}


def maps(name):
    kinds = {'base': '', 'orm': '_orm', 'normal': '_normal', 'glow': '_glow'}
    return {k: bpy.data.images.load(f'{assets}/textures/{name}/{name}{v}.png') for k, v in kinds.items() if os.path.exists(f'{assets}/textures/{name}/{name}{v}.png')}


def dyed(name, pictures, colour):
    material = kit.finished(name, pictures, 2.2)
    tree = material.node_tree
    bsdf = next(n for n in tree.nodes if n.type == 'BSDF_PRINCIPLED')
    link = bsdf.inputs['Emission Color'].links[0]
    mix = tree.nodes.new('ShaderNodeMix')
    mix.data_type, mix.blend_type = 'RGBA', 'MULTIPLY'
    mix.inputs['Factor'].default_value = 1
    a, b = [s for s in mix.inputs if s.type == 'RGBA'][:2]
    tree.links.new(link.from_socket, a)
    b.default_value = (*colour, 1)
    tree.links.new([s for s in mix.outputs if s.type == 'RGBA'][0], bsdf.inputs['Emission Color'])
    return material


def loaded(name):
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=f'{assets}/es/sources/{name}.glb')
    fresh = [o for o in bpy.data.objects if o not in before]
    return {o.name.split('.')[0]: o for o in fresh if o.type == 'MESH'}


def picture(name, shown, middle, wide, res, side):
    for obj in bpy.data.objects:
        if obj.type == 'MESH':
            obj.hide_render = obj not in shown
    camera = bpy.context.scene.camera
    camera.data.type, camera.data.ortho_scale = 'ORTHO', wide
    path = f'{assets}/textures/gui/{name}.png'
    kit.shoot(path, Vector(middle) + Vector(side) * 4, middle, 50, res, 96)
    print('LOOK', name)


kit.fresh()
kit.studio(False)
scene = bpy.context.scene
scene.render.film_transparent = True
scene.render.image_settings.color_mode = 'RGBA'
scene.view_settings.view_transform = 'Standard'
guns = loaded('guns')
pictures = maps('guns')
for gun, colour in GLOWS.items():
    material = dyed(gun, pictures, colour)
    at = Vector((0, 0, 1))
    made = []
    for part, place, turn in {
        'pulse': (('pulse', (0, 0, 0), 0), ('phial', (0, 0, 0), 0)),
        'orb': (('orb', (0, 0, 0), 0), ('drum', (0, -0.046, 0.062), 0)),
        'tether': (('tether', (0, 0, 0), 0), ('spool', (0, -0.040, 0.100), 0), ('wound', (0, -0.040, 0.100), 0),
                   ('stick', (0.026, -0.186, 0.042), 0.12), ('stick', (-0.026, -0.186, 0.042), -0.12)),
    }[gun]:
        obj = bpy.data.objects.new(gun + '_' + part, guns[part].data.copy())
        scene.collection.objects.link(obj)
        obj.matrix_world = Matrix.Translation(at + Vector(place)) @ Matrix.Rotation(turn, 4, 'Z') @ guns[part].matrix_world
        kit.dress(obj, material)
        made.append(obj)
    low = Vector([min((o.matrix_world @ v.co)[k] for o in made for v in o.data.vertices) for k in range(3)])
    high = Vector([max((o.matrix_world @ v.co)[k] for o in made for v in o.data.vertices) for k in range(3)])
    # with its muzzle to the left, a little from above and behind
    picture('gun_' + gun, made, (low + high) / 2, max(high.y - low.y, 2 * (high.z - low.z)) * 1.12, (512, 256), (0.95, 0.10, 0.24))
urn = loaded('urn')
body = urn['urn']
for rig in bpy.data.armatures:
    rig.pose_position = 'REST'
bpy.context.view_layer.update()
kit.dress(body, kit.finished('urn_done', maps('urn'), 1.5))
top = max((body.matrix_world @ v.co).z for v in body.data.vertices)
picture('general', [body], (0, -0.2, top * 0.80), top * 0.52, (256, 256), (-0.55, -0.90, 0.10))
