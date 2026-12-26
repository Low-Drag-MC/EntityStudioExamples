"""The sports car, as fat and as small as a bun: enamel, a grin, and wheels that turn."""
import math

import bpy
import bmesh
from mathutils import Matrix, Vector

from kit import ball, box, curved, dye, lathe, place, put, rings, spread, tube
from sewing import Skin, facing, patch

dye('car_red', (0.620, 0.014, 0.016), vein=(0.52, 0.010, 0.012), edge=(0.95, 0.30, 0.22), dirt=(0.16, 0.004, 0.005), rough=0.10, wear=0.15, bump=0.0)
dye('car_black', (0.014, 0.014, 0.017), edge=(0.06, 0.06, 0.07), rough=0.16, wear=0.2, bump=0.0)
dye('car_glass', (0.020, 0.045, 0.065), rough=0.04, metal=0.3, wear=0.0, bump=0.0)
dye('car_gold', (0.820, 0.560, 0.220), rough=0.22, metal=0.9, bump=0.0)
dye('car_tyre', (0.022, 0.021, 0.022), edge=(0.07, 0.07, 0.07), rough=0.75, bump=0.1)
dye('car_silver', (0.700, 0.720, 0.750), rough=0.18, metal=0.92, bump=0.0)
dye('car_light', (0.980, 0.930, 0.760), rough=0.08, kind='glow', glow=0.55, bump=0.0)
dye('car_tail', (0.900, 0.030, 0.030), rough=0.10, kind='glow', glow=0.45, bump=0.0)


def shaped():
    """A cage of a few corners, smoothed: nose, cabin, tail."""
    # along the car: y, half breadth, foot, belt, and how high its middle stands
    rows = [(-0.690, 0.215, 0.165, 0.275, 0.285), (-0.640, 0.285, 0.125, 0.330, 0.350), (-0.420, 0.335, 0.115, 0.415, 0.440), (-0.200, 0.325, 0.115, 0.430, 0.470), (0.060, 0.325, 0.115, 0.440, 0.480),
            (0.300, 0.345, 0.115, 0.470, 0.500), (0.540, 0.340, 0.130, 0.470, 0.490), (0.680, 0.270, 0.185, 0.430, 0.445)]
    loops = []
    for y, half, low, belt, top in rows:
        loops.append([(half * 0.80, y, low), (half, y, low + 0.05), (half * 1.02, y, (low + belt) / 2), (half * 0.90, y, belt), (half * 0.45, y, top), (-half * 0.45, y, top), (-half * 0.90, y, belt), (-half * 1.02, y, (low + belt) / 2), (-half, y, low + 0.05), (-half * 0.80, y, low)])
    return subdivided(rings(loops), 2)


def cabin():
    rows = [(-0.330, 0.225, 0.420, 0.430), (-0.170, 0.245, 0.420, 0.600), (0.020, 0.235, 0.430, 0.695), (0.200, 0.225, 0.430, 0.675), (0.420, 0.200, 0.430, 0.520), (0.500, 0.190, 0.430, 0.450)]
    loops = [[(half, y, low), (half * 0.96, y, low + (top - low) * 0.5), (half * 0.72, y, top), (0, y, top + 0.015), (-half * 0.72, y, top), (-half * 0.96, y, low + (top - low) * 0.5), (-half, y, low)] for y, half, low, top in rows]
    return subdivided(rings(loops), 2)


def subdivided(bm, levels):
    mesh = bpy.data.meshes.new('cage')
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new('cage', mesh)
    bpy.context.scene.collection.objects.link(obj)
    mod = obj.modifiers.new('soft', 'SUBSURF')
    mod.levels = mod.render_levels = levels
    done = bpy.data.meshes.new_from_object(obj.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    out = bmesh.new()
    out.from_mesh(done)
    bpy.data.objects.remove(obj)
    return out


def model(parts):
    shell, top = shaped(), cabin()
    skin, roof = Skin(shell), Skin(top)
    parts.add(shell, 'car_red', 'shell', smooth=180)
    parts.add(top, 'car_red', 'shell', smooth=180)

    def pane(surface, outline, frame, stuff='car_glass', thick=0.007):
        parts.add(patch(surface, outline, thick, frame, steps=(0.0, 0.5, 0.85, 0.97, 1.0), sunk=0.006), stuff, 'shell', smooth=60)
    before = Matrix.Translation((0, -0.215, 0.560)) @ Matrix.Rotation(math.radians(-48), 4, 'X')
    pane(roof, [(-0.168, -0.082), (0.168, -0.082), (0.158, 0.055), (0.100, 0.100), (-0.100, 0.100), (-0.158, 0.055)], before)
    behind = Matrix.Translation((0, 0.370, 0.585)) @ Matrix.Rotation(math.radians(180), 4, 'Z') @ Matrix.Rotation(math.radians(-55), 4, 'X')
    pane(roof, [(-0.125, -0.13), (0.125, -0.13), (0.125, 0.02), (0.075, 0.05), (-0.075, 0.05), (-0.125, 0.02)], behind)
    for s in (1, -1):
        side = Matrix.Translation((s * 0.6, 0, 0)) @ Matrix.Rotation(math.radians(90 * s), 4, 'Z')
        pane(roof, [(s * x, z) for x, z in ((-0.215, 0.480), (0.270, 0.480), (0.220, 0.560), (0.070, 0.632), (-0.050, 0.632), (-0.130, 0.580))], side)
        # the sill, and the line of gold over it
        pane(skin, [(s * x, z) for x, z in ((-0.235, 0.150), (0.235, 0.150), (0.225, 0.235), (0.10, 0.250), (-0.225, 0.205))], side, 'car_black', 0.009)
        line = [skin.ray((s * 2, y, z), (-s, 0, 0)) for y, z in ((-0.225, 0.225), (-0.05, 0.250), (0.10, 0.275), (0.235, 0.262))]
        parts.add(tube([p + n * 0.004 for p, n in line], 0.0075, 5), 'car_gold', 'shell', smooth=180)
        # mirrors
        parts.add(tube([(s * 0.235, -0.150, 0.500), (s * 0.300, -0.160, 0.520)], 0.014, 6), 'car_black', 'shell', smooth=80)
        parts.add(put(ball(0.050, 0.030, 0.034, 12, 8), (s * 0.325, -0.165, 0.528)), 'car_red', 'shell', smooth=180)
    # the stripe down its nose, black between two lines of gold
    above = Matrix.Translation((0, 0, 1.2)) @ Matrix(((1, 0, 0, 0), (0, 0, 1, 0), (0, -1, 0, 0), (0, 0, 0, 1)))
    pane(skin, [(-0.120, -0.320), (0.120, -0.320), (0.140, -0.450), (0.100, -0.615), (-0.100, -0.615), (-0.140, -0.450)], above, 'car_black')
    for s in (1, -1):
        line = [skin.ray((s * x, y, 2), (0, 0, -1)) for x, y in ((0.127, -0.315), (0.148, -0.450), (0.108, -0.620))]
        parts.add(tube([p + n * 0.004 for p, n in line], 0.0075, 5), 'car_gold', 'shell', smooth=180)

    # its face: lights that look, a grin
    for s in (1, -1):
        p, n = skin.near((s * 0.205, -0.660, 0.315))
        f = facing(p, (s * 0.42, -0.86, 0.30))
        parts.add(ball(0.083, 0.030, 0.066, 18, 10), 'car_black', 'shell', at=f, smooth=180)
        parts.add(ball(0.068, 0.036, 0.053, 18, 10), 'car_light', 'shell', at=f, smooth=180)
        parts.add(ball(0.030, 0.018, 0.034, 12, 8), 'pupil', 'shell', at=f @ place((-s * 0.012, -0.028, 0.004)), smooth=180)
        parts.add(tube([f @ Vector((-0.085, -0.022, 0.026 + (0.028 if s > 0 else 0))), f @ Vector((0, -0.040, 0.066)), f @ Vector((0.085, -0.022, 0.026 + (0.028 if s < 0 else 0)))], [0.014, 0.022, 0.014], 7), 'car_red', 'shell', smooth=180)
        p, n = skin.near((s * 0.190, 0.690, 0.360))
        parts.add(ball(0.075, 0.024, 0.026, 14, 8), 'car_tail', 'shell', at=facing(p, (s * 0.35, 0.93, 0.1)), smooth=180)
        parts.add(put(lathe([(0.032, 0), (0.036, 0.004), (0.036, 0.060), (0.026, 0.064), (0.024, 0.02), (0.0005, 0.02)], 14), (s * 0.095, 0.660, 0.175), (-90, 0, 0)), 'car_silver', 'shell', smooth=50)
    mouth = Matrix.Translation((0, -1.2, 0))
    grin = [(math.cos(math.radians(a)) * 0.150, 0.250 + math.sin(math.radians(a)) * 0.075) for a in spread(180, 360, 13)] + [(0.075, 0.236), (0.0, 0.231), (-0.075, 0.236)]
    parts.add(patch(skin, grin, 0.010, mouth, steps=(0.0, 0.6, 0.93, 1.0)), 'car_black', 'shell', smooth=50)
    for x in (-0.075, -0.025, 0.025, 0.075):
        a, n = skin.front(x, 0.238)
        b, m = skin.front(x, 0.200 if abs(x) > 0.05 else 0.188)
        parts.add(tube([a + n * 0.012, b + m * 0.012], 0.0065, 5), 'car_silver', 'shell', smooth=80)

    # the wing
    for s in (1, -1):
        parts.add(put(box(0.022, 0.060, 0.085, 1.0, 0.8), (s * 0.200, 0.575, 0.455)), 'car_black', 'shell', bevel=0.006, smooth=40)
    parts.add(put(rings([[(x, y, 0.0 + (0.012 if e else 0)) for x, y in ((-0.315, -0.055), (0.315, -0.055), (0.330, 0.060), (-0.330, 0.060))] for e in (0, 1)]), (0, 0.585, 0.535), (6, 0, 0)), 'car_red', 'shell', bevel=0.006, segments=2, smooth=40)

    # wheels
    for name, y in (('wheel_fl', -0.420), ('wheel_bl', 0.420)):
        turn = Matrix.Translation((0.360, y, 0.160)) @ Matrix.Rotation(math.radians(90), 4, 'Y')
        parts.add(lathe(curved([(0.100, -0.075), (0.148, -0.072), (0.161, -0.040), (0.161, 0.040), (0.148, 0.070), (0.108, 0.074), (0.100, 0.050)], 2), 28), 'car_tyre', name, at=turn, smooth=70, mirror=True)
        parts.add(lathe([(0.0005, 0.020), (0.100, 0.020), (0.106, 0.030), (0.108, 0.066), (0.098, 0.070), (0.096, 0.045)], 28), 'car_gold', name, at=turn, smooth=50, mirror=True)
        for i in range(5):
            spoke = turn @ Matrix.Rotation(math.radians(72 * i), 4, 'Z')
            parts.add(rings([[(-0.022, 0, 0.036), (0.022, 0, 0.036), (0.016, 0, 0.066), (-0.016, 0, 0.066)], [(-0.013, 0.100, 0.036), (0.013, 0.100, 0.036), (0.010, 0.100, 0.060), (-0.010, 0.100, 0.060)]]), 'car_gold', name, at=spoke, smooth=30, mirror=True)
        parts.add(lathe([(0.030, 0.060), (0.028, 0.076), (0.0005, 0.082)], 12), 'car_silver', name, at=turn, smooth=60, mirror=True)
        # the arch over it
        arch = [Vector((0.330, y + math.cos(math.radians(a)) * 0.185, 0.160 + math.sin(math.radians(a)) * 0.185)) for a in spread(-8, 188, 13)]
        parts.add(tube(arch, 0.026, 7), 'car_red', 'shell', smooth=180, mirror=True)
