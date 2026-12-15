"""Builds the example sports car from Khronos CarConcept (CC-BY 4.0): straightened wheels, plain PBR, no logos,
about 100k triangles, one skinned mesh on an armature, door / hood / trunk clips. Blender 5.x, background.

blender -b --factory-startup --python build_car.py -- <CarConcept.glb> <out.glb> <out dir for previews + json>
"""
import bpy, sys, math, json, os
import numpy as np
from mathutils import Vector, Matrix, Quaternion, kdtree

argv = sys.argv[sys.argv.index('--') + 1:]
SRC, OUT_GLB, OUT_DIR = argv[0], argv[1], argv[2]
os.makedirs(OUT_DIR, exist_ok=True)
# the car is built at this many times its real size: a player is 1.8 blocks tall with a head half a block across, and
# seated in the real-sized car the head stood out of the roof. Everything is measured on the real car and scaled when
# the bones and the meshes are made; dev/VehicleAssets.MODEL_SCALE is the same number
SCALE = 1.75
report = {'scale': SCALE}

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=SRC)
scene = bpy.context.scene
O = bpy.data.objects


def subtree(name):
    root = O[name]
    return [root] + [c for c in root.children_recursive]


def meshes(objs):
    return [o for o in objs if o.type == 'MESH']


# ---- which bone each part follows (from the file's own grouping)
WHEELS = {'fl': 'WheelFrontL', 'fr': 'WheelFrontR', 'rl': 'WheelRearL', 'rr': 'WheelRearR'}
group = {}
for key, empty in WHEELS.items():
    for o in meshes(subtree(empty)):
        group[o.name] = ('caliper_' + key) if 'BrakePad' in o.name else ('wheel_' + key)
for name, bone in (('BodyDoorLColor1', 'door_l'), ('BodyDoorRColor1', 'door_r'), ('BodyHood', 'hood'),
                   ('BodyRearPanelsColor1', 'trunk'), ('InteriorSteeringCylinder', 'steering_wheel')):
    for o in meshes(subtree(name)):
        group[o.name] = bone
for o in meshes(O):
    group.setdefault(o.name, 'body')

# ---- everything into world space, unparented, own data
for o in list(O):
    if o.type == 'MESH' and o.data.users > 1:
        o.data = o.data.copy()
for o in meshes(O):
    mw = o.matrix_world.copy()
    o.parent = None
    o.data.transform(mw)
    o.matrix_world = Matrix.Identity(4)
for o in list(O):
    if o.type == 'EMPTY':
        bpy.data.objects.remove(o)


def verts(o):
    a = np.empty(len(o.data.vertices) * 3)
    o.data.vertices.foreach_get('co', a)
    return a.reshape(-1, 3)


def rotate_parts(objs, centre, axis, angle):
    m = Matrix.Translation(centre) @ Matrix.Rotation(angle, 4, axis) @ Matrix.Translation(-centre)
    for o in objs:
        o.data.transform(m)


# ---- straighten the wheels: the front ones are modelled steered
wheel_centres = {}
wheel_radius = {}
for key, empty in WHEELS.items():
    parts = [o for o in meshes(O) if group[o.name] in ('wheel_' + key, 'caliper_' + key)]
    tyre = [o for o in parts if any(m and m.name == 'Tireside' for m in o.data.materials)][0]
    p = verts(tyre)
    c = p.mean(axis=0)
    _, _, vt = np.linalg.svd(p - c)
    axle = vt[2] if abs(vt[2][0]) > 0.5 else vt[2]
    yaw = math.atan2(axle[1], axle[0])
    if yaw > math.pi / 2: yaw -= math.pi
    if yaw < -math.pi / 2: yaw += math.pi
    if abs(yaw) > math.radians(0.3):
        rotate_parts(parts, Vector(c), Vector((0, 0, 1)), -yaw)
    p = verts(tyre)
    c = p.mean(axis=0)
    r = np.linalg.norm((p - c)[:, 1:3], axis=1).max()
    wheel_centres[key] = [float(v) for v in c]
    wheel_radius[key] = float(r)
    report.setdefault('wheel_toe_fixed_deg', {})[key] = round(math.degrees(yaw), 2)
report['wheel_centres'] = wheel_centres
report['wheel_radius'] = wheel_radius

# ---- the steering wheel: its plane, and turned back to straight if it is turned
steer_parts = [o for o in meshes(O) if group[o.name] == 'steering_wheel']
rim = np.vstack([verts(O[n]) for n in ('InteriorSteeringWheel01', 'InteriorSteeringWheel02')])
sc = rim.mean(axis=0)
_, _, vt = np.linalg.svd(rim - sc)
n = vt[2] if vt[2][1] > 0 else -vt[2]          # towards the driver (behind the wheel, +Y)
e1 = np.array([1.0, 0, 0]) - n * n[0]
e1 /= np.linalg.norm(e1)
e2 = np.cross(n, e1)
q2 = np.stack([(rim - sc) @ e1, (rim - sc) @ e2], axis=1)
best = (1e9, 0)
for deg in np.arange(-60, 60.01, 0.25):
    t = math.radians(deg)
    R = np.array([[math.cos(t), -math.sin(t)], [math.sin(t), math.cos(t)]])
    q = q2 @ R.T
    tree = kdtree.KDTree(len(q))
    for i, (x, y) in enumerate(q):
        tree.insert((x, y, 0), i)
    tree.balance()
    step = max(1, len(q) // 600)
    s = sum(tree.find((-x, y, 0))[2] for x, y in q[::step])
    if s < best[0]:
        best = (s, deg)
report['steering_turn_fixed_deg'] = best[1]
if abs(best[1]) > 0.5:
    rotate_parts(steer_parts, Vector(sc), Vector(n), math.radians(best[1]))
rim = np.vstack([verts(O[n_]) for n_ in ('InteriorSteeringWheel01', 'InteriorSteeringWheel02')])
rim_r = float(np.percentile(np.linalg.norm((rim - sc) - np.outer((rim - sc) @ n, n), axis=1), 95))
report['steering'] = {'centre': sc.tolist(), 'axis': n.tolist(), 'right_in_plane': e1.tolist(), 'up_in_plane': e2.tolist(),
                      'rim_radius': rim_r}

# ---- texture transforms baked into the first UV set
def principled(m):
    return next((x for x in m.node_tree.nodes if x.type == 'BSDF_PRINCIPLED'), None) if m and m.use_nodes else None


baked = {}
for m in {m for o in meshes(O) for m in o.data.materials if m}:
    maps = [x for x in m.node_tree.nodes if x.type == 'MAPPING']
    if not maps:
        continue
    keys = {(tuple(x.inputs['Location'].default_value), tuple(x.inputs['Rotation'].default_value),
             tuple(x.inputs['Scale'].default_value)) for x in maps}
    assert len(keys) == 1, m.name
    loc, rot, scale = next(iter(keys))
    uvname = None
    for x in maps:
        src = x.inputs['Vector'].links[0].from_node
        uvname = src.uv_map if src.type == 'UVMAP' else None
        for link in list(x.outputs['Vector'].links):
            m.node_tree.links.new(src.outputs[0], link.to_socket)
        m.node_tree.nodes.remove(x)
    baked[m.name] = (loc, rot[2], scale, uvname)

for o in meshes(O):
    me = o.data
    for mi, m in enumerate(me.materials):
        if not m or m.name not in baked:
            continue
        loc, rz, scale, uvname = baked[m.name]
        uv = me.uv_layers.get(uvname) if uvname else me.uv_layers[0]
        cz, sz = math.cos(rz), math.sin(rz)
        for poly in me.polygons:
            if poly.material_index != mi:
                continue
            for li in poly.loop_indices:
                u, v = uv.data[li].uv
                u, v = u * scale[0], v * scale[1]
                uv.data[li].uv = (cz * u - sz * v + loc[0], sz * u + cz * v + loc[1])
report['texture_transforms_baked'] = sorted(baked)

# ---- plain PBR: no clearcoat, transmission, iridescence; emissive no stronger than 1; logos gone
logo = next(i for i in bpy.data.images if tuple(i.size) == (512, 128) and any(
    n.type == 'TEX_IMAGE' and n.image == i for m in bpy.data.materials if m.use_nodes for n in m.node_tree.nodes
    if m.name == 'License'))


def srgb_to_linear(c):
    return ((c + 0.055) / 1.055) ** 2.4 if c > 0.04045 else c / 12.92


for m in bpy.data.materials:
    p = principled(m)
    if not p:
        continue
    p.inputs['Coat Weight'].default_value = 0
    if 'Thin Film Thickness' in p.inputs:
        p.inputs['Thin Film Thickness'].default_value = 0
    ec = p.inputs['Emission Color']
    if ec.is_linked and ec.links[0].from_node.type == 'TEX_IMAGE' and ec.links[0].from_node.image == logo:
        m.node_tree.links.remove(ec.links[0])
        ec.default_value = (0, 0, 0, 1)
        p.inputs['Emission Strength'].default_value = 0
    s = p.inputs['Emission Strength'].default_value
    if s > 1:
        if not ec.is_linked:
            ec.default_value = tuple(min(1.0, c * s) for c in ec.default_value[:3]) + (1,)
        p.inputs['Emission Strength'].default_value = 1
    # ES reads one UV set, and the occlusion map is on the second
    for node in m.node_tree.nodes:
        if node.type == 'GROUP' and node.node_tree and node.node_tree.name.startswith('glTF Material Output'):
            for inp in node.inputs:
                for link in list(inp.links):
                    m.node_tree.links.remove(link)
    if p.inputs['Transmission Weight'].default_value > 0:      # the glass
        p.inputs['Transmission Weight'].default_value = 0
        p.inputs['Base Color'].default_value = (0.02, 0.025, 0.03, 1)
        p.inputs['Alpha'].default_value = 0.35
        p.inputs['Roughness'].default_value = 0.05
        p.inputs['Metallic'].default_value = 0
        m.surface_render_method = 'BLENDED'

# the paint's flakes are a fine noise normal map meant to glint under the clear coat, which is gone: without the coat
# they only roughen the paint into plastic. The metal under them, which Blender writes as no metallic factor, stays
for name in ('Paint 1 Carmine', 'Paint 2 Carmine'):
    m = bpy.data.materials[name]
    normal = principled(m).inputs['Normal']
    assert normal.is_linked, name + ' has no flakes to take off'
    for link in list(normal.links):
        m.node_tree.links.remove(link)

# the lamps are lit at run time (brake, headlights), so they are dark in the file: an emissive written here stays lit
# under a shader pack whatever the game says
def lamp(name, base):
    p = principled(bpy.data.materials[name])
    p.inputs['Base Color'].default_value = base + (1,)
    p.inputs['Emission Color'].default_value = (0, 0, 0, 1)
    p.inputs['Emission Strength'].default_value = 0
    p.inputs['Roughness'].default_value = 0.15
    p.inputs['Metallic'].default_value = 0


lamp('Brakelight', (0.18, 0.006, 0.006))
lamp('Headlight', (0.75, 0.78, 0.8))
lamp('Signallight', (0.35, 0.12, 0.0))

# the plate: plain, with a border
W, H = 256, 64
plate = bpy.data.images.new('license_plate', W, H, alpha=False)
px = np.ones((H, W, 4), dtype=np.float32)
px[:, :, :3] = 0.86
px[:3, :, :3] = px[-3:, :, :3] = px[:, :3, :3] = px[:, -3:, :3] = 0.08
plate.pixels.foreach_set(px.ravel())
plate.pack()
lic = bpy.data.materials['License']
next(n for n in lic.node_tree.nodes if n.type == 'TEX_IMAGE' and n.image == logo).image = plate

# the tyre wall: its colour map is one grey but for the two logos, which its normal map also carries
tm = bpy.data.materials['Tireside']
tp = principled(tm)
col_node = tp.inputs['Base Color'].links[0].from_node
nrm_node = tp.inputs['Normal'].links[0].from_node.inputs['Color'].links[0].from_node
ci = col_node.image
cw, ch = ci.size
cpx = np.array(ci.pixels[:], dtype=np.float32).reshape(ch, cw, 4)
bg = np.median(cpx.reshape(-1, 4), axis=0)
tm.node_tree.links.remove(tp.inputs['Base Color'].links[0])
tp.inputs['Base Color'].default_value = tuple(srgb_to_linear(float(c)) for c in bg[:3]) + (1,)
mask = (np.abs(cpx[:, :, :3] - bg[:3]).max(axis=2) > 0.05)
for _ in range(6):
    grown = mask.copy()
    grown[1:, :] |= mask[:-1, :]; grown[:-1, :] |= mask[1:, :]
    grown[:, 1:] |= mask[:, :-1]; grown[:, :-1] |= mask[:, 1:]
    mask = grown
ni = nrm_node.image
assert tuple(ni.size) == (cw, ch)
npx = np.array(ni.pixels[:], dtype=np.float32).reshape(ch, cw, 4)
npx[mask] = (0.5, 0.5, 1.0, 1.0)
clean = bpy.data.images.new('tyre_wall_normal', cw, ch, alpha=False)
clean.colorspace_settings.name = 'Non-Color'
clean.pixels.foreach_set(npx.ravel())
clean.pack()
nrm_node.image = clean
report['tyre_logo_pixels'] = int(mask.sum())

# ---- fewer triangles: the dense parts most
def tris(o):
    return sum(len(p.vertices) - 2 for p in o.data.polygons)


before = sum(tris(o) for o in meshes(O))
for o in meshes(O):
    t = tris(o)
    if 'Wipers' in o.name and 'Base' not in o.name:
        r = 0.06
    elif group[o.name].startswith('wheel_') and 'Rim' in o.name:
        r = 0.3
    elif group[o.name].startswith('caliper_'):
        r = 0.3
    elif t > 2000:
        r = 0.55
    else:
        continue
    mod = o.modifiers.new('decimate', 'DECIMATE')
    mod.ratio = r
    mod.use_collapse_triangulate = True
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.modifier_apply(modifier=mod.name)
after = sum(tris(o) for o in meshes(O))
report['triangles'] = {'before': before, 'after': after}

# ---- the armature: every bone upright with no roll is the car's own frame once exported (x left, y up, z forward),
# but the steering wheel's, which points along its column so a turn about its own Y turns the wheel
fc = {k: Vector(v) for k, v in wheel_centres.items()}
door_l = [o for o in meshes(O) if group[o.name] == 'door_l']
door_r = [o for o in meshes(O) if group[o.name] == 'door_r']
hood = [o for o in meshes(O) if group[o.name] == 'hood']
trunk = [o for o in meshes(O) if group[o.name] == 'trunk']


def bounds(objs):
    p = np.vstack([verts(o) for o in objs])
    return p.min(axis=0), p.max(axis=0)


dl_min, dl_max = bounds(door_l)
dr_min, dr_max = bounds(door_r)
h_min, h_max = bounds(hood)
t_min, t_max = bounds(trunk)
hinge = {
    'door_l': Vector((dl_max[0] - 0.08, dl_min[1] + 0.03, 0.55)),
    'door_r': Vector((dr_min[0] + 0.08, dr_min[1] + 0.03, 0.55)),
    'hood': Vector((0, h_max[1] - 0.02, h_max[2] - 0.03)),
    'trunk': Vector((0, t_min[1] + 0.02, t_max[2] - 0.03)),
}

# seats: a diamond, the driver at the front in the middle; where a rider's hips go, on the cushion
seat_parts = verts(O['InteriorSeatsColor2'])


def cushion(x0, x1, y0, y1):
    p = seat_parts[(seat_parts[:, 0] > x0) & (seat_parts[:, 0] < x1) & (seat_parts[:, 1] > y0) & (seat_parts[:, 1] < y1)]
    return p


seats = {}
for name, (x0, x1, y0, y1) in {'seat_driver': (-0.3, 0.3, -1.15, -0.1), 'seat_left': (0.2, 0.8, -0.5, 0.6),
                               'seat_right': (-0.8, -0.2, -0.5, 0.6), 'seat_rear': (-0.3, 0.3, 0.3, 1.35)}.items():
    p = cushion(x0, x1, y0, y1)
    # the cushion: the lower half of the part, its back third (the hips sit back against the backrest)
    low = p[p[:, 2] < np.percentile(p[:, 2], 50)]
    back = low[low[:, 1] > np.percentile(low[:, 1], 55)]
    seats[name] = [float(back[:, 0].mean()), float(back[:, 1].mean()), float(np.percentile(low[:, 2], 90))]
report['seats'] = seats

hl = meshes([O['BodyHeadlights']])
hp = verts(hl[0])
headlights = {'headlight_l': [float(hp[hp[:, 0] > 0][:, 0].mean()), float(hp[:, 1].min()), float(hp[:, 2].mean())],
              'headlight_r': [float(hp[hp[:, 0] < 0][:, 0].mean()), float(hp[:, 1].min()), float(hp[:, 2].mean())]}
report['headlights'] = headlights

arm_data = bpy.data.armatures.new('sports_car')
arm = bpy.data.objects.new('sports_car', arm_data)
scene.collection.objects.link(arm)
bpy.context.view_layer.objects.active = arm
bpy.ops.object.mode_set(mode='EDIT')
eb = arm_data.edit_bones
UP = Vector((0, 0, 0.2))


def bone(name, head, parent=None, tail=None, deform=True):
    """A bone at a place measured on the real car, made at SCALE."""
    b = eb.new(name)
    b.head = Vector(head) * SCALE
    b.tail = (Vector(tail) if tail is not None else Vector(head) + UP) * SCALE
    b.roll = 0
    b.use_deform = deform
    if parent:
        b.parent = eb[parent]
    return b


bone('root', (0, 0, 0))
bone('body', (0, 0, 0), 'root')
for k, c in fc.items():
    bone('wheel_' + k, c, 'body')
    bone('caliper_' + k, c, 'body')
for k, h in hinge.items():
    bone(k, h, 'body')
scv = Vector(sc)
nv = Vector(n)
bone('steering_wheel', scv, 'body', tail=scv + nv * 0.15)
e1v, e2v = Vector(e1), Vector(e2)
grip = rim_r * 0.97
# each hand on a pivot of its own, the wheel's twin: it turns with the wheel only as far as an arm reaches round the
# rim, then the hand slides on it (the blueprint's to clamp)
bone('grip_l', scv, 'body', tail=scv + nv * 0.15, deform=False)
bone('grip_r', scv, 'body', tail=scv + nv * 0.15, deform=False)
# the hands at a quarter to three: the driver's left is the car's left (+X)
bone('hand_target_l', scv + e1v * grip + e2v * 0.02, 'grip_l', tail=scv + e1v * grip + e2v * 0.02 + nv * 0.1, deform=False)
bone('hand_target_r', scv - e1v * grip + e2v * 0.02, 'grip_r', tail=scv - e1v * grip + e2v * 0.02 + nv * 0.1, deform=False)
for k, p in seats.items():
    bone(k, p, 'body', deform=False)
for k, p in headlights.items():
    bone(k, p, 'body', deform=False)
bpy.ops.object.mode_set(mode='OBJECT')
report['bones'] = [b.name for b in arm_data.bones]
# on the real car, as every other place in the report
report['hand_targets'] = {b: list(arm_data.bones[b].head_local / SCALE) for b in ('hand_target_l', 'hand_target_r')}

# ---- names a file can carry: materials and textures become asset files of the same name
import re


def ident(s):
    return re.sub(r'[^a-z0-9]+', '_', s.lower()).strip('_')


RENAME = {'Material_2': 'trim_black', 'Paint 1 Carmine': 'paint', 'Paint 2 Carmine': 'paint_dark',
          'Interior 3 Carmine': 'interior_red', 'Brakelight': 'brake_light', 'Headlight': 'head_light',
          'Signallight': 'signal_light'}
used = {m for o in meshes(O) for m in o.data.materials if m}
for m in used:
    m.name = RENAME.get(m.name, ident(m.name))
for m in used:
    for node in m.node_tree.nodes:
        if node.type != 'TEX_IMAGE' or not node.image or node.image.name.startswith(('license', 'tyre')):
            continue
        out = node.outputs['Color'].links
        to = out[0].to_node if out else None
        role = 'normal' if to is not None and to.type == 'NORMAL_MAP' else (
            'emission' if to is not None and to.type == 'BSDF_PRINCIPLED' and out[0].to_socket.name == 'Emission Color'
            else 'color' if to is not None and to.type == 'BSDF_PRINCIPLED' else 'data')
        if node.image.name.startswith('Image_'):
            node.image.name = m.name + '_' + role
for o in meshes(O):
    while len(o.data.uv_layers) > 1:
        o.data.uv_layers.remove(o.data.uv_layers[-1])

# ---- skinned meshes, each part weighted fully to its bone. The lamps are meshes of their own: a material's
# parameters are set per renderer, for everything it draws
for o in meshes(O):
    vg = o.vertex_groups.new(name=group[o.name])
    vg.add(list(range(len(o.data.vertices))), 1.0, 'REPLACE')


def part_of(o):
    names = {m.name for m in o.data.materials if m}
    if 'brake_light' in names:
        return 'sports_car_brake_lights'
    if 'head_light' in names:
        return 'sports_car_head_lights'
    return 'sports_car_body'


parts = {}
for o in meshes(O):
    parts.setdefault(part_of(o), []).append(o)
for name, objs in parts.items():
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs:
        o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    if len(objs) > 1:
        bpy.ops.object.join()
    joined = bpy.context.view_layer.objects.active
    joined.name = name
    joined.data.name = name
    joined.data.transform(Matrix.Scale(SCALE, 4))
    joined.parent = arm
    mod = joined.modifiers.new('armature', 'ARMATURE')
    mod.object = arm
report['meshes'] = {name: sum(len(p.vertices) - 2 for p in O[name].data.polygons) for name in parts}
report['materials'] = sorted(m.name for m in used)
for mesh in bpy.data.meshes:
    if hasattr(mesh, 'gltf2_variant_mesh_data'):
        mesh.gltf2_variant_mesh_data.clear()
if hasattr(scene, 'gltf2_KHR_materials_variants_variants'):
    scene.gltf2_KHR_materials_variants_variants.clear()

# ---- clips: each moves only its own bone
scene.render.fps = 30
arm.animation_data_create()
arm.rotation_mode = 'QUATERNION'
for pb in arm.pose.bones:
    pb.rotation_mode = 'QUATERNION'


def keyframes(clip, bone_name, keys):
    """keys: (frame, axis, degrees) in the bone's own frame."""
    action = bpy.data.actions.new(clip)
    arm.animation_data.action = action
    pb = arm.pose.bones[bone_name]
    for frame, axis, deg in keys:
        pb.rotation_quaternion = Quaternion(axis, math.radians(deg))
        pb.keyframe_insert('rotation_quaternion', frame=frame)
    for fc_ in action.fcurves if hasattr(action, 'fcurves') else []:
        for kp in fc_.keyframe_points:
            kp.interpolation = 'BEZIER'
    pb.rotation_quaternion = Quaternion()
    track = arm.animation_data.nla_tracks.new()
    track.name = clip
    strip = track.strips.new(clip, int(keys[0][0]), action)
    arm.animation_data.action = None
    return action


Y = Vector((0, 1, 0))   # upright bones: their own Y is the car's up
X = Vector((1, 0, 0))   # and their X the car's left
keyframes('idle', 'root', [(0, Y, 0), (1, Y, 0)])
for side, sign in (('l', -1), ('r', 1)):
    b = 'door_' + side
    keyframes(b + '_open', b, [(0, Y, 0), (12, Y, sign * 70)])
    keyframes(b + '_close', b, [(0, Y, sign * 70), (12, Y, 0)])
    keyframes(b + '_open_close', b, [(0, Y, 0), (10, Y, sign * 70), (22, Y, sign * 70), (34, Y, 0)])
keyframes('hood_open', 'hood', [(0, X, 0), (18, X, -50)])
keyframes('hood_close', 'hood', [(0, X, -50), (18, X, 0)])
keyframes('trunk_open', 'trunk', [(0, X, 0), (18, X, 45)])
keyframes('trunk_close', 'trunk', [(0, X, 45), (18, X, 0)])

# ---- previews: rest, and posed (doors / hood open, wheels steered and turned, steering wheel turned)
def render(path, cam_loc, target=(0, 0, 0.5), lens=35):
    cam_data = bpy.data.cameras.new('cam')
    cam_data.lens = lens
    cam = bpy.data.objects.new('cam', cam_data)
    scene.collection.objects.link(cam)
    cam.location = Vector(cam_loc) * SCALE
    d = (Vector(target) - Vector(cam_loc)) * SCALE
    cam.rotation_euler = d.to_track_quat('-Z', 'Y').to_euler()
    scene.camera = cam
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)
    bpy.data.objects.remove(cam)


arm.animation_data.use_nla = False     # the clips' tracks would pose the previews
scene.render.engine = 'BLENDER_WORKBENCH'
scene.display.shading.light = 'STUDIO'
scene.display.shading.color_type = 'MATERIAL'
scene.display.shading.show_cavity = True
scene.render.resolution_x, scene.render.resolution_y = 960, 540
for m in bpy.data.materials:
    p = principled(m)
    if p:
        m.diffuse_color = p.inputs['Base Color'].default_value
        m.metallic = p.inputs['Metallic'].default_value
        m.roughness = p.inputs['Roughness'].default_value
render(os.path.join(OUT_DIR, 'rest_front.png'), (4.5, -6.5, 2.2))
render(os.path.join(OUT_DIR, 'rest_rear.png'), (-4.5, 6.0, 2.0))
render(os.path.join(OUT_DIR, 'rest_side.png'), (8.5, -0.2, 0.6), lens=40)
pb = arm.pose.bones
pb['door_l'].rotation_quaternion = Quaternion(Y, math.radians(-70))
pb['hood'].rotation_quaternion = Quaternion(X, math.radians(-50))
pb['trunk'].rotation_quaternion = Quaternion(X, math.radians(45))
for k in ('fl', 'fr'):
    pb['wheel_' + k].rotation_quaternion = Quaternion(Y, math.radians(25)) @ Quaternion(X, math.radians(30))
    pb['caliper_' + k].rotation_quaternion = Quaternion(Y, math.radians(25))
pb['steering_wheel'].rotation_quaternion = Quaternion(Y, math.radians(90))
render(os.path.join(OUT_DIR, 'posed_front.png'), (4.5, -6.5, 2.2))
render(os.path.join(OUT_DIR, 'posed_cockpit.png'), (0.9, 0.6, 1.9), target=(0, -1.0, 0.6), lens=28)
for p_ in pb:
    p_.rotation_quaternion = Quaternion()

# ---- export
arm.animation_data.use_nla = True
bpy.ops.export_scene.gltf(
    filepath=OUT_GLB, export_format='GLB', export_yup=True, export_apply=False,
    export_animations=True, export_animation_mode='NLA_TRACKS', export_force_sampling=False,
    export_skins=True, export_def_bones=False, export_leaf_bone=False, export_extras=False,
    export_materials='EXPORT', export_image_format='AUTO', export_texcoords=True, export_normals=True,
    export_tangents=False, export_unused_images=False)
with open(os.path.join(OUT_DIR, 'car_report.json'), 'w') as f:
    json.dump(report, f, indent=1)
print('REPORT', json.dumps(report))
