"""Several things that share one set of pictures: each is built where it stands in its own prefab, set apart for the bake, and exported as a mesh of its own."""
import math
import os
import sys
import time

import bpy
from mathutils import Matrix, Vector

import kit


def split(obj, names):
    """A mesh for each of the names, which are its vertex groups."""
    made = {}
    for name in names:
        copy = obj.copy()
        copy.data = obj.data.copy()
        bpy.context.scene.collection.objects.link(copy)
        group = copy.vertex_groups[name].index
        kit.select([copy])
        for v in copy.data.vertices:
            v.select = not any(g.group == group and g.weight > 0.5 for g in v.groups)
        for e in copy.data.edges:
            e.select = copy.data.vertices[e.vertices[0]].select or copy.data.vertices[e.vertices[1]].select
        for f in copy.data.polygons:
            f.select = any(copy.data.vertices[i].select for i in f.vertices)
        bpy.ops.object.mode_set(mode='EDIT')
        bpy.ops.mesh.select_mode(type='VERT')
        bpy.ops.mesh.delete(type='VERT')
        bpy.ops.object.mode_set(mode='OBJECT')
        copy.vertex_groups.clear()
        made[name] = copy
    return made


def build(name, model, assets, faces, res, size, apart, views, finer=None, margin=0.004):
    """apart: how far each part stands from its place while it is baked. views(folder, mark, meshes) takes pictures."""
    import build_fish
    only = bool(os.environ.get('ONLY'))
    look = os.environ.get('LOOK') and os.path.abspath(os.environ['LOOK'])
    start = time.time()
    kit.fresh()
    parts = kit.Parts(7)
    model(parts)
    for obj in parts.objects:
        by = apart.get(obj.vertex_groups[0].name)
        if by:
            obj.data.transform(Matrix.Translation(by))
    names = sorted({obj.vertex_groups[0].name for obj in parts.objects})
    mesh = parts.joined(name + '_all')
    had = build_fish.triangles(mesh)
    if only:
        build_fish.plain(mesh)
        print('LOOK', name, had, 'triangles in', names)
        views(look, 'q', mesh)
        return
    build_fish.thinned(mesh, faces)
    kit.unwrap(mesh, margin, finer=finer)
    maps = kit.bake_all(mesh, name, f'{assets}/textures/sea', res, size)
    while mesh.data.color_attributes:
        mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
    for a in [a.name for a in mesh.data.attributes if a.name in ('Own', 'Paint')]:
        mesh.data.attributes.remove(mesh.data.attributes[a])
    kit.dress(mesh, kit.finished(name + '_done', maps))
    if look:
        views(look, 'b', mesh)
    kit.dress(mesh, bpy.data.materials.new(name))
    made = split(mesh, names)
    for which, obj in made.items():
        obj.name = obj.data.name = f'{name}_{which}'
        by = apart.get(which)
        if by:
            obj.data.transform(Matrix.Translation(-Vector(by)))
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.export(f'{assets}/es/sources/{name}.glb', list(made.values()))
    print('LOOK', name, had, '->', build_fish.triangles(mesh), 'triangles', {k: build_fish.triangles(v) for k, v in made.items()}, round(time.time() - start, 1), 's')


def run(build_it):
    args = sys.argv[sys.argv.index('--') + 1:]
    kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/fishing'))
    try:
        build_it(os.path.abspath(args[0]))
    except Exception:
        import traceback
        for line in traceback.format_exc().splitlines()[-9:]:
            print('LOOK', line)


def shots(folder, mark, name, list_, light=1.0, res=(960, 600)):
    os.makedirs(folder, exist_ok=True)
    kit.studio(False)
    bpy.context.scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.55
    for obj in bpy.data.objects:
        if obj.type == 'LIGHT':
            obj.location = Vector(obj.location) * 0.6 * light
            obj.data.energy *= 0.30 * light * light
            obj.data.size *= light
    for shot, at, to, lens in list_:
        kit.shoot(f'{folder}/{name}_{mark}_{shot}.png', Vector(at), Vector(to), lens, res, 24)
    for obj in [o for o in bpy.data.objects if o.type in ('LIGHT', 'CAMERA')]:
        bpy.data.objects.remove(obj)
