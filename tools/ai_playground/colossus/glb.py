"""Writes objects as a .glb the game's importer takes."""
import json
import os
import struct

import bpy
import numpy as np


def write(objects, path, animated=False):
    path = os.path.abspath(path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    bpy.ops.object.select_all(action='DESELECT')
    for each in objects:
        each.select_set(True)
    moves = dict(export_animations=True, export_animation_mode='NLA_TRACKS', export_force_sampling=False,
                 export_optimize_animation_size=True, export_def_bones=False, export_leaf_bone=False) if animated else dict(export_animations=False)
    bpy.ops.export_scene.gltf(
        filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True, export_skins=animated,
        export_extras=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True, export_normals=True,
        export_tangents=False, export_vertex_color='ACTIVE', export_all_vertex_colors=False,
        export_active_vertex_color_when_no_material=True, **moves)
    float_colours(path)
    print('LOOK wrote', path, os.path.getsize(path))


def float_colours(path):
    """The exporter writes corners' colours as short integers; the game's importer reads floats only. It takes them for
    light, and turns them into what a screen shows: here they are numbers, so they are turned the other way first."""
    with open(path, 'rb') as file:
        data = file.read()
    length = struct.unpack_from('<I', data, 12)[0]
    gltf = json.loads(data[20:20 + length])
    binary = data[28 + length:]
    parts = [binary[v.get('byteOffset', 0):v.get('byteOffset', 0) + v['byteLength']] for v in gltf['bufferViews']]
    done = set()
    for mesh in gltf['meshes']:
        for primitive in mesh['primitives']:
            at = primitive['attributes'].get('COLOR_0')
            if at is None or at in done:
                continue
            done.add(at)
            accessor = gltf['accessors'][at]
            assert accessor['componentType'] == 5123 and accessor['type'] == 'VEC4' and not accessor.get('byteOffset')
            old = np.frombuffer(parts[accessor['bufferView']], np.uint16)
            colours = (old.astype(np.float32) / 65535).reshape(-1, 4)
            shown = colours[:, :3]
            colours[:, :3] = np.where(shown <= 0.04045, shown / 12.92, ((shown + 0.055) / 1.055) ** 2.4)
            parts[accessor['bufferView']] = colours.tobytes()
            accessor['componentType'] = 5126
            accessor.pop('normalized', None)
    whole = b''
    for view, part in zip(gltf['bufferViews'], parts):
        view['byteOffset'], view['byteLength'] = len(whole), len(part)
        view.pop('byteStride', None)
        whole += part + bytes(-len(part) % 4)
    gltf['buffers'][0]['byteLength'] = len(whole)
    text = json.dumps(gltf, separators=(',', ':')).encode()
    text += b' ' * (-len(text) % 4)
    with open(path, 'wb') as file:
        file.write(struct.pack('<4sII', b'glTF', 2, 28 + len(text) + len(whole)))
        file.write(struct.pack('<I4s', len(text), b'JSON') + text + struct.pack('<I4s', len(whole), b'BIN\0') + whole)
