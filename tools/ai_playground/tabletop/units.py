"""blender -b --factory-startup --python units.py -- <assets folder> <unit>...: units as the game reads them.

Writes es/sources/<unit>.glb with its clips, heights/<unit>.png for the shadows, and textures/unit/<unit>*.png. Always all: the unwrapping does not come out the
same twice. Set LOOK to a folder for a picture of each as well.
"""
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
from mathutils import Matrix

import kit
import moves

args = sys.argv[sys.argv.index('--') + 1:]
assets, names = os.path.abspath(args[0]), args[1:]


def thinned(mesh, faces):
    """Fewer faces, its small parts keeping theirs: they are what one knows it by."""
    have = sum(len(p.vertices) - 2 for p in mesh.data.polygons)
    if have > faces:
        mod = mesh.modifiers.new('fewer', 'DECIMATE')
        mod.ratio = faces / have
        kit.apply(mesh)
        kit.shade(mesh, 52)
    return sum(len(p.vertices) - 2 for p in mesh.data.polygons)


def build(name):
    start = time.time()
    kit.fresh()
    figure = moves.figure(name)
    body = figure.body
    parts = kit.Parts()
    figure.module.model(parts)
    mesh = parts.joined(name)
    count = thinned(mesh, figure.faces)
    kit.unwrap(mesh, 0.004)
    maps = kit.bake_all(mesh, name, f'{assets}/textures/unit', figure.res, 1.0)
    print('LOOK', name, count, 'triangles, baked', round(time.time() - start, 1))
    # its colours are in its pictures now
    while mesh.data.color_attributes:
        mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
    look = os.environ.get('LOOK') and os.path.abspath(os.environ['LOOK'])
    if look:
        kit.dress(mesh, kit.finished(name + '_done', maps))
        kit.studio()
        tall = max(max(v.co.z for v in mesh.data.vertices), 0.75 * (max(v.co.x for v in mesh.data.vertices) - min(v.co.x for v in mesh.data.vertices)))
        for shot, at in (('front', (0.9, -2.7, 1.3)), ('back', (-1.1, 2.6, 1.6))):
            kit.shoot(f'{look}/{name}_{shot}.png', tuple(tall * a for a in at), (0, 0, tall * 0.48), 62, (640, 640), 24)
        for obj in [o for o in bpy.data.objects if o != mesh]:
            bpy.data.objects.remove(obj)
    kit.dress(mesh, bpy.data.materials.new(name))
    mesh.name = mesh.data.name = name
    # ---- as small as it is in the game
    k = figure.k
    small = Matrix.Scale(k, 4)
    mesh.data.transform(small)
    if figure.speed:
        kit.heights(mesh, f'{assets}/heights/{name}.png')
    armature = kit.rig(name + '_rig', {bone: (kit.Vector(head) * k, kit.Vector(tail) * k, parent) for bone, (head, tail, parent) in body.bones.items()})
    kit.bind(mesh, armature)
    for swing in figure.swings:
        swing.gravity *= k

    def posed(t, clip):
        return {bone: (turn, None if moved is None else moved * k) for bone, (turn, moved) in body.pose(clip.at(t, body.stance())).items()}
    for clip in figure.clips():
        kit.write_clip(armature, clip, lambda t, c=clip: posed(t, c), figure.swings)
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.export(f'{assets}/es/sources/{name}.glb', [armature, mesh])
    size = [max(v.co[i] for v in mesh.data.vertices) - min(v.co[i] for v in mesh.data.vertices) for i in range(3)]
    print('LOOK', name, 'size', [round(s, 3) for s in size], 'high', round(max(v.co.z for v in mesh.data.vertices), 3), 'bones', len(body.bones), 'done', round(time.time() - start, 1))


for name in names or moves.NAMES:
    build(name)
