"""blender ... moves_look.py -- <piece> <out dir> <clip>...: each clip as a strip of poses, seen from its front left."""
import importlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit

args = sys.argv[sys.argv.index('--') + 1:]
piece, out, wanted = args[0], args[1], args[2:]
os.makedirs(out, exist_ok=True)
kit.fresh()
module, moves = importlib.import_module(piece), importlib.import_module(piece + '_moves')
parts = kit.Parts()
module.model(parts)
mesh = parts.joined(piece)
for name, colour in (('stone', (0.8, 0.78, 0.72)), ('stone2', (0.4, 0.43, 0.5)), ('metal', (0.9, 0.6, 0.2)),
                     ('cloth', (0.08, 0.2, 0.6)), ('glow', (0.4, 0.9, 1))):
    kit.slot(name).diffuse_color = (*colour, 1)
armature = kit.rig(piece + '_rig', module.BODY.bones)
kit.bind(mesh, armature)
kit.studio()
scene = kit.bpy.context.scene
for clip in moves.clips():
    if wanted and clip.name not in wanted:
        continue
    action = kit.write_clip(armature, clip, lambda t, c=clip: module.BODY.pose(c.at(t, moves.STAND)), moves.SWINGS)
    kit.rest_pose(armature)
    armature.animation_data.action = action
    armature.animation_data.action_slot = action.slots[0]
    count = 12
    for i in range(count):
        frame = clip.seconds * kit.FPS * i / (count if clip.loop else count - 1)
        scene.frame_set(int(frame), subframe=frame % 1)
        scene.display.shading.color_type = 'MATERIAL'
        kit.shoot(f'{out}/{piece}_{clip.name}_{i:02d}.png', (3.6, -3.6, 1.7), (0, -0.2, 1.0), 62, (300, 380), fast=True)
    print('LOOK', clip.name, clip.seconds)
