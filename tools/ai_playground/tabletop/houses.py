"""blender -b --factory-startup --python houses.py -- <assets folder> <name>...: buildings and things as the game reads them.

Writes es/sources/<name>.glb and textures/thing/<name>*.png, and heights/<name>.png: how high it is over each place of its
foot, kit.TEXELS to a block, for the shadows (client/Relief.java). Set LOOK to a folder for pictures; with LOOK_ONLY it writes nothing else.
"""
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy

import kit
import mouse_houses
import pieces
import room
import things
import toy_houses

ALL = {**toy_houses.ALL, **mouse_houses.ALL, **things.ALL, **room.ALL}
RES = {'toys_keep': 1024, 'mice_keep': 1024, 'toys_barracks': 1024, 'mice_barracks': 1024, 'toys_workshop': 1024, 'mice_workshop': 1024, **things.RES, **room.RES}
# what throws a shadow while the game runs; the room's are baked (light.py)
SHADOWS = {*toy_houses.ALL, *mouse_houses.ALL, 'buttons', 'matches', 'book', 'block', 'ball', 'crayon', 'camp', 'engine', 'wagon'}
FACES = {**room.FACES, 'mice_supply': 9000, 'buttons': 3600, 'toys_barracks': 7600, 'mice_barracks': 7600}

args = sys.argv[sys.argv.index('--') + 1:]
kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/tabletop'))
assets, names = os.path.abspath(args[0]), args[1:] or list(ALL)


def thinned(mesh, faces):
    have = sum(len(p.vertices) - 2 for p in mesh.data.polygons)
    if have > faces:
        mod = mesh.modifiers.new('fewer', 'DECIMATE')
        mod.ratio = faces / have
        kit.apply(mesh)
        kit.shade(mesh, 46)


def build(name):
    start = time.time()
    kit.fresh()
    p = pieces.Built(sum(map(ord, name)))
    ALL[name](p)
    mesh = p.marked(name)
    if name in FACES:
        thinned(mesh, FACES[name])
    tris = sum(len(f.vertices) - 2 for f in mesh.data.polygons)
    size = [round(max(v.co[i] for v in mesh.data.vertices) - min(v.co[i] for v in mesh.data.vertices), 3) for i in range(3)]
    print('LOOK', name, tris, 'triangles', len(p.pieces), 'pieces, size', size, 'built', round(time.time() - start, 1))
    look, only = os.environ.get('LOOK'), os.environ.get('LOOK_ONLY')
    tall = max(size[2], 0.7 * max(size[0], size[1]))
    k = 0.45

    def shots():
        for shot, at in (('front', (1.5, -2.6, 1.9)), ('back', (-1.7, 2.3, 1.7))):
            kit.shoot(f'{os.path.abspath(look)}/{name}_{shot}.png', tuple(tall * a for a in at), (0, 0, size[2] * 0.42), 58, (720, 640), 32)
    if only:
        kit.studio()
        for slot in mesh.material_slots:
            kit.look(slot.material, 'base', k)
            n = slot.material.node_tree
            emission = next(x for x in n.nodes if x.type == 'EMISSION')
            source = emission.inputs['Color']
            bsdf = n.nodes.new('ShaderNodeBsdfPrincipled')
            if source.links:
                n.links.new(source.links[0].from_socket, bsdf.inputs['Base Color'])
            else:
                bsdf.inputs['Base Color'].default_value = source.default_value
            c = kit.LOOKS[slot.material.name]
            bsdf.inputs['Roughness'].default_value, bsdf.inputs['Metallic'].default_value = c['rough'], c['metal']
            if c['kind'] == 'glow':
                bsdf.inputs['Emission Color'].default_value, bsdf.inputs['Emission Strength'].default_value = (*c['base'], 1), 3.0
            n.links.new(bsdf.outputs[0], next(x for x in n.nodes if x.type == 'OUTPUT_MATERIAL').inputs['Surface'])
        bpy.context.scene.cycles.device = 'CPU'
        shots()
        return
    maps = None
    if name in room.UNBAKED:
        kit.unwrap(mesh, 0.003)
    else:
        if name in SHADOWS:
            kit.heights(mesh, f'{assets}/heights/{name}.png')
        kit.unwrap(mesh, 0.003)
        maps = kit.bake_all(mesh, name, f'{assets}/textures/thing', RES.get(name, 512), k)
    for spare in ('Paint',):
        if mesh.data.color_attributes.get(spare):
            mesh.data.color_attributes.remove(mesh.data.color_attributes[spare])
    if look and maps:
        kit.dress(mesh, kit.finished(name + '_done', maps))
        kit.studio()
        shots()
    kit.dress(mesh, bpy.data.materials.new(name))
    mesh.vertex_groups.clear()
    mesh.data.color_attributes.active_color = mesh.data.color_attributes['Place']
    mesh.data.color_attributes.render_color_index = 0
    mesh.name = mesh.data.name = name
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.export(f'{assets}/es/sources/{name}.glb', [mesh])
    print('LOOK', name, 'done', round(time.time() - start, 1))


for name in names:
    build(name)
