"""blender ... icons.py -- <assets folder>: the goods and the owl's face for the interface, from the finished files."""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy

import kit

SIZE = 128
GOODS = ['bread', 'jam', 'cheese', 'teapot', 'fireflies', 'blanket', 'boots', 'duck', 'clock', 'crystal', 'astrolabe', 'potion']


def ready(assets, sheet):
    maps = {name: bpy.data.images.load(f'{assets}/textures/{sheet}/{sheet}{end}.png')
            for name, end in (('base', ''), ('normal', '_normal'), ('orm', '_orm'), ('glow', '_glow'))}
    return kit.finished(sheet, maps, 1.6)


def glass():
    pane = bpy.data.materials.new('pane')
    n = kit.Nodes(pane)
    clear = n.new('ShaderNodeBsdfPrincipled', {'Base Color': (0.85, 1, 1), 'Roughness': 0.03, 'Alpha': 0.18})
    n.set(n.new('ShaderNodeOutputMaterial').inputs['Surface'], clear.outputs[0])
    return pane


def scene(turn):
    kit.studio(False)
    render = bpy.context.scene.render
    render.film_transparent = True
    render.image_settings.color_mode = 'RGBA'
    bpy.context.scene.world.node_tree.nodes['Background'].inputs[1].default_value = 1.1
    bpy.context.scene.view_settings.view_transform = 'Standard'
    for light in bpy.data.lights:
        light.energy *= turn


def load(assets, name):
    bpy.ops.import_scene.gltf(filepath=f'{assets}/es/sources/{name}.glb')
    return [o for o in bpy.context.selected_objects if o.type == 'MESH']


def good(assets, name):
    kit.fresh()
    objects = load(assets, name)
    done, pane = ready(assets, 'goods'), glass()
    seen = []
    for obj in objects:
        if obj.data.name.startswith('flaw'):
            obj.hide_render = True
            continue
        kit.dress(obj, pane if obj.data.name.startswith('glass') else done)
        seen.append(obj)
    points = [o.matrix_world @ v.co for o in seen for v in o.data.vertices]
    low = kit.Vector([min(p[a] for p in points) for a in range(3)])
    high = kit.Vector([max(p[a] for p in points) for a in range(3)])
    middle = (low + high) / 2
    scene(0.42)
    far = 4.0
    at = middle + kit.Vector((math.sin(0.5) * math.cos(0.42), -math.cos(0.5) * math.cos(0.42), math.sin(0.42))) * far
    # as large as fits: its corners as the camera has them
    way = (middle - at).normalized()
    right = way.cross(kit.Vector((0, 0, 1))).normalized()
    up = right.cross(way)
    across = [(p - middle).dot(right) for p in points]
    along = [(p - middle).dot(up) for p in points]
    middle += right * (min(across) + max(across)) / 2 + up * (min(along) + max(along)) / 2
    at += right * (min(across) + max(across)) / 2 + up * (min(along) + max(along)) / 2
    size = max(max(across) - min(across), max(along) - min(along)) * 1.08
    kit.shoot(f'{assets}/textures/gui/{name}.png', at, middle, 36 * far / size, (SIZE, SIZE), 96)


def owl(assets):
    kit.fresh()
    done = ready(assets, 'owl')
    for obj in load(assets, 'owl'):
        kit.dress(obj, done)
    scene(0.8)
    kit.shoot(f'{assets}/textures/gui/owl.png', (1.0, -5.0, 1.95), (0.0, 0, 1.80), 36 * 5.1 / 1.30, (SIZE, SIZE), 96)


if __name__ == '__main__':
    assets = os.path.abspath(sys.argv[sys.argv.index('--') + 1])
    only = sys.argv[sys.argv.index('--') + 2:]
    os.makedirs(f'{assets}/textures/gui', exist_ok=True)
    for name in only or GOODS + ['owl']:
        owl(assets) if name == 'owl' else good(assets, name)
        print('LOOK', name)
