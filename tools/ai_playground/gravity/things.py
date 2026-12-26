"""blender ... things.py -- <set> <assets folder> <china folder> [size] [quick folder]: things that are not alive, several in one picture.

A set is a module with NODES: {name: a function that adds the thing's parts, about its own origin}. Written to es/sources/<set>.glb,
each a mesh of its name, and textures/<set>/<set>*.png.
"""
import importlib
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
from mathutils import Matrix

import kit

args = sys.argv[sys.argv.index('--') + 1:]
which, assets, kit.CHINA['folder'] = args[:3]
size = int(args[3]) if len(args) > 3 else 2048
quick = os.path.abspath(args[4]) if len(args) > 4 else None
start = time.time()
APART = 6.0


def main():
    kit.fresh()
    module = importlib.import_module(which)
    made = []
    for i, (name, add) in enumerate(module.NODES.items()):
        parts = kit.Parts(seed=i + 1)
        add(parts)
        obj = parts.joined(name)
        layer = obj.data.attributes.new('Which', 'INT', 'FACE')
        layer.data.foreach_set('value', [i] * len(obj.data.polygons))
        # far from the next, or one would lie in the other's shade
        obj.data.transform(Matrix.Translation((APART * i, 0, 0)))
        made.append(obj)
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons))
    for c in kit.LOOKS.values():
        for one in c.get('prints', ()):
            one['at'] = tuple(kit.Vector(one['at']) + kit.Vector((APART * list(module.NODES).index(one['of']), 0, 0)))
    kit.select(made)
    bpy.ops.object.join()
    whole = bpy.context.view_layer.objects.active
    kit.unwrap(whole, 0.0016)
    maps = kit.bake_all(whole, which, quick or f'{assets}/textures/{which}', size, getattr(module, 'SCALE', 0.5))
    print('LOOK baked', round(time.time() - start, 1))
    done = kit.finished(which, maps)
    objects = []
    for i, name in enumerate(module.NODES):
        part = bpy.data.objects.new(name + '_', whole.data.copy())
        bpy.context.scene.collection.objects.link(part)
        bm = bmesh.new()
        bm.from_mesh(part.data)
        layer = bm.faces.layers.int['Which']
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f[layer] != i], context='FACES')
        bm.to_mesh(part.data)
        bm.free()
        kit.dress(part, done)
        part.vertex_groups.clear()
        part.data.transform(Matrix.Translation((-APART * i, 0, 0)))
        for attribute in ('Own', 'Which', 'Paint'):
            if attribute in part.data.attributes:
                part.data.attributes.remove(part.data.attributes[attribute])
        objects.append(part)
    bpy.data.objects.remove(whole)
    for obj in objects:
        obj.name = obj.data.name = obj.name[:-1]
        while obj.data.color_attributes:
            obj.data.color_attributes.remove(obj.data.color_attributes[0])
    if quick:
        kit.studio()
        module.pose({o.name: o for o in objects}, kit, quick)
    else:
        os.makedirs(f'{assets}/es/sources', exist_ok=True)
        kit.select(objects)
        bpy.ops.export_scene.gltf(filepath=f'{assets}/es/sources/{which}.glb', export_format='GLB', export_yup=True, export_apply=False, use_selection=True, export_animations=False,
                                  export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True, export_normals=True, export_tangents=False)
    print('LOOK done', round(time.time() - start, 1))


main()
