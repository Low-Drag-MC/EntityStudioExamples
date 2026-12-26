"""One mesh put together out of many pieces, each hung on a bone, with what the game's materials read of it.

Corners carry: a normal, a place in the material's picture (blocks / TILE), and a colour:
red how open it is to the sky, green a number of its own, blue how mossy the stone is or how freely what grows on it
moves, alpha with which part of the giant it does (1, then an eighth less for each: head, left shoulder, hips).
"""
import bmesh
import bpy
import numpy as np

TILE = 4.0
PARTS = {'head': 1, 'jaw': 1, 'shoulder.L': 2, 'hips': 3}


def blender(p):
    """From the table's axes to Blender's."""
    p = np.asarray(p, float)
    return np.stack([-p[..., 0], p[..., 2], p[..., 1]], -1)


class Skin:
    def __init__(self, bones, materials):
        self.bones = {name: i for i, name in enumerate(bones)}
        self.materials = {name: i for i, name in enumerate(materials)}
        self.v, self.n, self.uv, self.c, self.f, self.m, self.b = [], [], [], [], [], [], []
        self.count = 0

    def add(self, material, bone, points, faces, normals, uv, colours):
        """All of them by point; a point with two places in the picture has to be there twice. bone may be one for each point."""
        k = len(points)
        self.v.append(np.asarray(points, float))
        self.n.append(np.asarray(normals, float))
        self.uv.append(np.asarray(uv, float))
        colours = np.array(colours, float)
        if isinstance(bone, str):
            colours[:, 3] = 1 - PARTS.get(bone, 0) / 8
        self.c.append(colours)
        self.f.append(np.asarray(faces, int) + self.count)
        self.m.append(np.full(len(faces), self.materials[material]))
        self.b.append(np.full(k, self.bones[bone]) if isinstance(bone, str) else np.asarray(bone))
        self.count += k

    def boxed(self, points, faces, scale=1 / TILE, shift=None):
        """Points doubled where the side one looks at them from changes: (which points, faces, uv)."""
        a, b, c = (points[faces[:, i]] for i in range(3))
        side = np.abs(np.cross(b - a, c - a)).argmax(1)
        key = faces + side[:, None] * len(points)
        used, back = np.unique(key.ravel(), return_inverse=True)
        which, sides = used % len(points), used // len(points)
        p = points[which] + (0 if shift is None else shift[which])
        uv = np.where((sides == 0)[:, None], p[:, [2, 1]], np.where((sides == 1)[:, None], p[:, [0, 2]], p[:, [0, 1]]))
        return which, back.reshape(faces.shape), uv * scale

    def object(self, name):
        """The mesh, in Blender's axes, with a group for each bone."""
        v = blender(np.concatenate(self.v))
        n = blender(np.concatenate(self.n))
        n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
        f = np.concatenate(self.f)
        uv, c, b, m = (np.concatenate(x) for x in (self.uv, self.c, self.b, self.m))
        data = bpy.data.meshes.new(name)
        data.vertices.add(len(v))
        data.vertices.foreach_set('co', v.ravel())
        data.loops.add(len(f) * 3)
        data.loops.foreach_set('vertex_index', f.ravel())
        data.polygons.add(len(f))
        data.polygons.foreach_set('loop_start', np.arange(len(f)) * 3)
        data.polygons.foreach_set('material_index', m)
        data.polygons.foreach_set('use_smooth', np.ones(len(f), bool))
        data.update(calc_edges=True)
        data.uv_layers.new(name='uv').data.foreach_set('uv', uv[f.ravel()].ravel())
        data.color_attributes.new('Color', 'FLOAT_COLOR', 'POINT').data.foreach_set('color', c.ravel())
        data.normals_split_custom_set_from_vertices(n)
        for material in self.materials:
            data.materials.append(bpy.data.materials.get(material) or bpy.data.materials.new(material))
        made = bpy.data.objects.new(name, data)
        bpy.context.scene.collection.objects.link(made)
        for bone, i in self.bones.items():
            group = made.vertex_groups.new(name=bone)
            mine = np.nonzero(b == i)[0]
            if len(mine):
                group.add(mine.tolist(), 1.0, 'REPLACE')
        return made
