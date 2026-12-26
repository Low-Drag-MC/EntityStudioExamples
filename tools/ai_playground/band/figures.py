"""blender -b --factory-startup --python figures.py -- <assets folder> <out dir> [name...]: the band as posters.py prints it, each
in a pose of its clips, in a hard light and with nothing behind."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit
from kit import Vector, bpy

# model, clip, second, where the camera is, what it looks at, its lens
SHOTS = {
    'snap': ('snap', 'wild', 0.55, (1.1, -4.6, 0.75), (0.02, 0.0, 1.36), 62),
    'jack': ('jack', 'cheer', 0.62, (-0.9, -4.6, 0.55), (0.0, 0.0, 1.62), 60),
    'boom': ('boom', 'wild', 0.30, (0.15, -5.2, 0.60), (0.0, 0.0, 1.30), 58),
    'frog': ('frog', 'cheer', 0.60, (0.35, -3.0, 0.75), (0.0, 0.0, 0.66), 70),
}

args = sys.argv[sys.argv.index('--') + 1:]
assets, out, wanted = args[0], args[1], args[2:] or list(SHOTS)
os.makedirs(out, exist_ok=True)
for shot in wanted:
    name, clip_name, second, at, to, lens = SHOTS[shot]
    kit.fresh()
    # the model as the game has it: its pictures fit no other unwrapping
    bpy.ops.import_scene.gltf(filepath=f'{assets}/es/sources/{name}.glb')
    mesh = next(o for o in bpy.data.objects if o.type == 'MESH' and len(o.data.vertices) > 2000)
    armature = next(o for o in bpy.data.objects if o.type == 'ARMATURE')
    for other in [o for o in bpy.data.objects if o not in (mesh, armature)]:
        bpy.data.objects.remove(other)
    folder = f'{assets}/textures/{name}'
    maps = {key: bpy.data.images.load(f'{folder}/{name}{end}.png') for key, end in (('base', ''), ('normal', '_normal'), ('orm', '_orm'), ('glow', '_glow'))}
    kit.dress(mesh, kit.finished(name + '_done', maps, 1.6))
    armature.animation_data_create()
    armature.animation_data.use_nla = False
    action = next(a for a in bpy.data.actions if a.name.split('.')[0].split('_')[0] == clip_name)
    armature.animation_data.action = action
    armature.animation_data.action_slot = action.slots[0]
    frame = second * kit.FPS
    scene = bpy.context.scene
    scene.frame_set(int(frame), subframe=frame % 1)
    kit.studio(ground=False)
    for light, power, where in (('key', 1500, (-3.2, -5, 5.5)), ('rim', 1600, (4.5, 3.5, 4.0)), ('fill', 60, (4, -5, 1))):
        obj = bpy.data.objects[light]
        obj.data.energy, obj.location = power, where
        obj.rotation_euler = (Vector((0, 0, 1.4)) - Vector(where)).to_track_quat('-Z', 'Y').to_euler()
        obj.data.color = (1, 1, 1)
    scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.35
    scene.render.film_transparent = True
    scene.view_settings.view_transform = 'Standard'
    kit.shoot(f'{out}/{shot}.png', Vector(at), Vector(to), lens, (1152, 1536), 48)
    print('LOOK', shot)
