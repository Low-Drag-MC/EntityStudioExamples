"""blender -b --factory-startup --python look.py -- <piece> <out dir> [clay|baked]: a piece from the front and the back."""
import importlib
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit

piece, out = sys.argv[sys.argv.index('--') + 1:][:2]
how = (sys.argv[sys.argv.index('--') + 1:] + ['clay'])[2]
os.makedirs(out, exist_ok=True)
start = time.time()
kit.fresh()
module = importlib.import_module(piece)
parts = kit.Parts()
module.model(parts)
obj = parts.joined(piece)
tris = sum(len(p.vertices) - 2 for p in obj.data.polygons)
top = max(v.co.z for v in obj.data.vertices)
print('LOOK', piece, 'tris', tris, 'height', round(top, 3), 'built', round(time.time() - start, 1))
shots = [('front', (1.9, -4.4, 1.9)), ('back', (-2.2, 4.2, 2.1))]
kit.studio()
if how == 'clay':
    for name, colour, metal, rough in (('stone', (0.75, 0.73, 0.68), 0, 0.4), ('stone2', (0.35, 0.38, 0.43), 0, 0.5),
                                       ('metal', (0.93, 0.62, 0.22), 1, 0.3), ('cloth', (0.05, 0.13, 0.42), 0, 0.8),
                                       ('glow', (0.3, 0.8, 1), 0, 0.5)):
        n = kit.Nodes(kit.slot(name))
        bsdf = n.new('ShaderNodeBsdfPrincipled', {'Base Color': colour, 'Metallic': metal, 'Roughness': rough})
        if name == 'glow':
            n.set(bsdf.inputs['Emission Color'], colour)
            bsdf.inputs['Emission Strength'].default_value = 3
        n.set(n.new('ShaderNodeOutputMaterial').inputs['Surface'], bsdf.outputs[0])
    for name, at in shots:
        kit.shoot(f'{out}/{piece}_{name}.png', kit.Vector(at) * (top / 2.0), (0, 0, top * 0.5), 62, (560, 800), 40)
else:
    kit.unwrap(obj)
    t = time.time()
    maps = kit.bake_all(obj, piece, out, 1024, top / 2.0)
    print('LOOK baked', round(time.time() - t, 1))
    for court in ('ivory', 'ember'):
        kit.dress(obj, kit.finished(court, maps, court))
        for name, at in shots:
            kit.shoot(f'{out}/{piece}_{court}_{name}.png', kit.Vector(at) * (top / 2.0), (0, 0, top * 0.5), 62, (560, 800), 40)
print('LOOK done', round(time.time() - start, 1))
