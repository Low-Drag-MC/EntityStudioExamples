"""blender ... moves_look.py -- <model> <out dir> <clip>...: each clip as a strip of poses, seen from its front left."""
import importlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit

args = sys.argv[sys.argv.index('--') + 1:]
name, out, wanted = args[0], os.path.abspath(args[1]), args[2:]
os.makedirs(out, exist_ok=True)
kit.fresh()
module, moves = importlib.import_module(name), importlib.import_module(name + '_moves')
parts = kit.Parts()
module.model(parts)
mesh = parts.joined(name)
for slot in mesh.material_slots:
    c = kit.LOOKS[slot.material.name]
    slot.material.diffuse_color = (*c['base'], 1)
armature = kit.rig(name + '_rig', module.BODY.bones)
kit.bind(mesh, armature)
kit.studio()
scene = kit.bpy.context.scene
low = min(0.0, min(v.co.z for v in mesh.data.vertices))
tall = max(v.co.z for v in mesh.data.vertices) - low
if low < -0.1:
    armature.location.z = -low + 0.2
    tall *= 1.4
for clip in moves.clips():
    if wanted and clip.name not in wanted:
        continue
    action = kit.write_clip(armature, clip, lambda t, c=clip: module.BODY.pose(c.at(t, moves.STAND)), moves.SWINGS)
    kit.rest_pose(armature)
    armature.animation_data.action = action
    armature.animation_data.action_slot = action.slots[0]
    count = 10
    for i in range(count):
        frame = clip.seconds * kit.FPS * i / (count if clip.loop else count - 1)
        scene.frame_set(int(frame), subframe=frame % 1)
        scene.display.shading.color_type = 'MATERIAL'
        kit.shoot(f'{out}/{name}_{clip.name}_{i:02d}.png', (1.5 * tall, -3.0 * tall, 1.05 * tall), (0, -0.1, 0.52 * tall), 62, (330, 330), fast=True)
    print('LOOK', clip.name, clip.seconds)
