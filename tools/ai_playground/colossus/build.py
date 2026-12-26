"""The giant as the game imports it: its mesh on the table's bones, and every clip.

    blender -b --factory-startup --python tools/ai_playground/colossus/build.py -- [quick]

Writes es/sources/colossus.glb. With `quick` it keeps the mesh of the last time (tmp/) and only makes the clips anew.
"""
import os
import sys

import bpy
from mathutils import Quaternion, Vector

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import clips
import glb
import model

KEPT = os.path.abspath(os.path.join(HERE, '..', '..', '..', 'tmp', 'colossus_mesh.blend'))
OUT = os.path.abspath(os.path.join(model.ASSETS, 'es', 'sources', 'colossus.glb'))


def armature():
    data = bpy.data.armatures.new('colossus')
    made = bpy.data.objects.new('colossus', data)
    bpy.context.scene.collection.objects.link(made)
    bpy.context.view_layer.objects.active = made
    made.select_set(True)
    bpy.ops.object.mode_set(mode='EDIT')
    for name, (head, parent) in clips.BONES.items():
        bone = data.edit_bones.new(name)
        # all upright: a bone's own axes are the body's, whatever limb it is
        bone.head, bone.tail = head, head + Vector((0, 0, 1))
        bone.align_roll(Vector((0, -1, 0)))
        if parent:
            bone.parent = data.edit_bones[parent]
    bpy.ops.object.mode_set(mode='OBJECT')
    for bone in made.pose.bones:
        bone.rotation_mode = 'QUATERNION'
    return made


def body(quick):
    if quick and os.path.exists(KEPT):
        with bpy.data.libraries.load(KEPT) as (there, here):
            here.objects = ['colossus_body']
        made = bpy.data.objects['colossus_body']
        bpy.context.scene.collection.objects.link(made)
        return made
    skin = model.make()
    made = skin.object('colossus_body')
    os.makedirs(os.path.dirname(KEPT), exist_ok=True)
    bpy.data.libraries.write(KEPT, {made})
    return made


def export(rig, mesh, path):
    rig.animation_data.action = None
    for bone in rig.pose.bones:
        bone.rotation_quaternion, bone.location = Quaternion(), Vector()
    for track in rig.animation_data.nla_tracks:
        track.mute = False
    glb.write([rig, mesh], path, animated=True)


def main():
    arguments = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.scene.render.fps = clips.FPS
    rig = armature()
    mesh = body('quick' in arguments)
    mesh.parent = rig
    mesh.modifiers.new('armature', 'ARMATURE').object = rig
    for clip in clips.clips().values():
        clips.bake(rig, clip)
    export(rig, mesh, OUT)
    print('LOOK', len(mesh.data.polygons), 'triangles')


if __name__ == '__main__':
    main()
