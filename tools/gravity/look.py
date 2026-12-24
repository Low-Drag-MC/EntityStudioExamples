"""blender -b --factory-startup --python look.py -- <model> <out dir> [flat|baked] [puff|slim]: a model from all sides."""
import importlib
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit

args = sys.argv[sys.argv.index('--') + 1:]
name, out = args[0], os.path.abspath(args[1])
how = (args + ['flat'])[2] if len(args) > 2 else 'flat'
shape = {args[3]: 1.0} if len(args) > 3 else {}
os.makedirs(out, exist_ok=True)
start = time.time()
kit.fresh()
kit.CHINA['folder'] = os.environ.get('CHINA', 'tmp/showcase/gravity/china')
module = importlib.import_module(name)
parts = kit.Parts()
module.model(parts)
obj = parts.joined(name)
tris = sum(len(p.vertices) - 2 for p in obj.data.polygons)
top = max(v.co.z for v in obj.data.vertices)
print('LOOK', name, 'tris', tris, 'height', round(top, 3), 'built', round(time.time() - start, 1))
low = min(v.co.z for v in obj.data.vertices)
if low < -0.01:
    obj.location.z, top = -low + 0.15, top - low + 0.15
tall = max(0.75, top)
shots = [('front', (0.35 * tall, -2.9 * tall, 0.75 * tall)), ('side', (2.6 * tall, -1.4 * tall, 0.7 * tall)), ('back', (-1.4 * tall, 2.6 * tall, 0.9 * tall))]
kit.studio()
if how == 'flat':
    # the looks themselves on the model, as the baking reads them
    for slot in obj.material_slots:
        kit.look(slot.material, 'base', 1.0)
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
        if c['kind'] == 'china':
            for what, socket in (('metal', 'Metallic'),):
                own = n.nodes.new('ShaderNodeAttribute')
                own.attribute_name = 'Own'
                n.links.new(kit.painted(kit.Nodes.over(slot.material), own.outputs['Vector'], c, True), bsdf.inputs[socket])
        n.links.new(bsdf.outputs[0], next(x for x in n.nodes if x.type == 'OUTPUT_MATERIAL').inputs['Surface'])
    kit.bpy.context.scene.cycles.device = 'CPU'
else:
    kit.unwrap(obj, 0.002)
    maps = kit.bake_all(obj, name, out, 2048, 1.0)
    print('LOOK baked', round(time.time() - start, 1))
    kit.dress(obj, kit.finished(name + '_done', maps))
for shot, at in shots:
    kit.shoot(f'{out}/{name}_{shot}{"".join("_" + k for k in shape)}.png', kit.Vector(at), (0, 0, top * 0.5), 62, (640, 800), 40)
    print('LOOK shot', shot, round(time.time() - start, 1))
face = kit.Vector((0, -0.2 * tall, top * 0.80))
kit.shoot(f'{out}/{name}_face{"".join("_" + k for k in shape)}.png', kit.Vector((0.25 * top, -1.7 * top, top * 0.95)), face, 75, (640, 640), 40)
print('LOOK done', round(time.time() - start, 1))
