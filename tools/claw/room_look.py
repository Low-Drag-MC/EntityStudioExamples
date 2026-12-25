"""blender -b --factory-startup --python room_look.py -- <out.jpg> <module.function,...> <eye x,y,z> <target x,y,z> [lens]: what stands in the arcade, quickly."""
import importlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy

import kit
from joinery import G

args = sys.argv[sys.argv.index('--') + 1:]
out, names = os.path.abspath(args[0]), args[1].split(',')
eye, target = ([float(v) for v in a.split(',')] for a in args[2:4])
lens = float(args[4]) if len(args) > 4 else 30
kit.fresh()
kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/claw'))
parts = kit.Parts()
for name in names:
    module, made = name.split('.')
    getattr(importlib.import_module(module), made)(parts)

print('LOOK triangles', sum(len(p.vertices) - 2 for o in parts.objects for p in o.data.polygons))
for material in bpy.data.materials:
    c = kit.LOOKS.get(material.name)
    if not c:
        continue
    n = kit.Nodes(material)
    end, bsdf = n.new('ShaderNodeOutputMaterial'), n.new('ShaderNodeBsdfPrincipled')
    n.set(end.inputs['Surface'], bsdf.outputs[0])
    base = c['base']
    if c['kind'] == 'paper':
        own = n.new('ShaderNodeAttribute', attribute_name='Own').outputs['Vector']
        base = n.new('ShaderNodeTexImage', {'Vector': own}, image=bpy.data.images.load(f"{kit.DRAWN['folder']}/{c['sheet']}.png", check_existing=True), extension='REPEAT').outputs['Color']
    n.set(bsdf.inputs['Base Color'], base)
    bsdf.inputs['Roughness'].default_value, bsdf.inputs['Metallic'].default_value = c['rough'], c['metal']
    if material.name == 'neon':
        base = n.new('ShaderNodeAttribute', attribute_name='Tint').outputs['Color']
    if c['glow']:
        n.set(bsdf.inputs['Emission Color'], base)
        bsdf.inputs['Emission Strength'].default_value = 4 * c['glow']
kit.studio(False)
w = bpy.context.scene.world.node_tree.nodes['Background']
w.inputs[0].default_value, w.inputs[1].default_value = (0.5, 0.55, 0.7, 1), float(os.environ.get('SKY', 0.7))
for lamp in [o for o in bpy.data.objects if o.type == 'LIGHT']:
    lamp.data.energy *= float(os.environ.get('SKY', 1))
kit.shoot(out, G(*eye), G(*target), lens, (1280, 800), 48)
