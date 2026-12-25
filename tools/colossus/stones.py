"""Lays the giant's stones, roots and carved lines into a Skin."""
import bpy
import numpy as np

import giant
from stone import Rock, mesh, noise, rough, shade, slope


def mossy(p, n, open_, seed):
    """Moss lies on what looks up, and in the cracks."""
    up = np.clip((n[:, 1] - 0.25) / 0.6, 0, 1)
    patch = 0.5 + 0.9 * rough(p, 1.6, 3, seed)
    return np.clip(up * (0.35 + patch) + (1 - open_) * 0.7 * np.clip(patch, 0, 1) - 0.15, 0, 1)


def fewer(points, faces, share):
    """The same shape of fewer triangles."""
    data = bpy.data.meshes.new('whole')
    data.from_pydata(points.tolist(), [], faces.tolist())
    made = bpy.data.objects.new('whole', data)
    bpy.context.scene.collection.objects.link(made)
    made.modifiers.new('fewer', 'DECIMATE').ratio = share
    small = made.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
    small.calc_loop_triangles()
    p = np.empty(len(small.vertices) * 3)
    small.vertices.foreach_get('co', p)
    f = np.empty(len(small.loop_triangles) * 3, int)
    small.loop_triangles.foreach_get('vertices', f)
    bpy.data.objects.remove(made)
    bpy.data.meshes.remove(data)
    return p.reshape(-1, 3), f.reshape(-1, 3)


def lay(skin, share=0.17, log=print):
    seed = 11
    for part in giant.PARTS:
        for side in ((1, '.R'), (-1, '.L')) if part.both else ((1, ''),):
            seed += 7
            s, end = side
            low, high = np.array(part.low, float), np.array(part.high, float)
            form, carvings = part.form, part.carvings
            if s < 0:
                form = giant.mirrored(form)
                low[0], high[0] = -high[0], -low[0]
                carvings = [giant.Carving(c.at * [-1, 1, 1], c.right * [-1, 1, 1], c.up, c.lines, c.wide, c.group + 1) for c in carvings]
                for c in carvings:
                    c.out = -np.cross(c.right, c.up)
            rock = Rock(form, low, high, part.size, seed, cut=giant.carved(form, *carvings) if carvings else None, **part.rock)
            points, faces = fewer(*mesh(rock.far, low, high, part.step), share)
            n = slope(rock.far, points)
            _, cell, seam, inner = rock.far(points, whole=True)
            open_ = shade(rock.far, points, n)
            tint = np.where(inner, 0.0, rock.tint[cell])
            moss = np.where(inner, 0.55, mossy(points, n, open_, seed))
            # no two stones show the same piece of the picture
            shift = np.stack([rock.tint[cell] * 3.7, rock.tint[(cell * 5 + 1) % len(rock.tint)] * 3.1, rock.tint[(cell * 3 + 2) % len(rock.tint)] * 2.9], 1)
            which, faces, uv = skin.boxed(points, faces, shift=shift)
            colours = np.stack([open_, tint, moss, np.ones(len(points))], 1)[which]
            skin.add('stone', part.bone + end, points[which], faces, n[which], uv, colours)
            for c in carvings:
                inlay(skin, part.bone + end, c, rock.far)
            log('LOOK', part.name + end, len(rock.seeds), 'stones', len(faces), 'triangles')
    for part in giant.ROOTS:
        for s, end in ((1, '.R'), (-1, '.L')) if part.both else ((1, ''),):
            seed += 7
            low, high = np.array(part.low, float), np.array(part.high, float)
            form = part.form
            if s < 0:
                form = giant.mirrored(form)
                low[0], high[0] = -high[0], -low[0]
            far = giant.twisted(form, (low + high) / 2, seed)
            points, faces = fewer(*mesh(far, low, high, 0.08), share * 0.8)
            n = slope(far, points)
            open_ = shade(far, points, n) * 0.6
            which, faces, uv = skin.boxed(points, faces)
            colours = np.stack([open_, 0.5 + 0.5 * noise(points, 0.4, seed), 0.25 + 0 * open_, 1 + 0 * open_], 1)[which]
            skin.add('wood', part.bone + (end if part.bone + end in skin.bones else ''), points[which], faces, n[which], uv, colours)


def inlay(skin, bone, carving, far):
    """A strip of light along each line, on the floor of its groove. Its colour tells which lines light up with it."""
    for line in carving.lines:
        # finer than the line is told, for the stone under it is uneven
        parts = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(line, axis=0), axis=1))])
        at = np.linspace(0, parts[-1], max(3, int(parts[-1] / 0.09)))
        fine = np.stack([np.interp(at, parts, line[:, i]) for i in (0, 1)], 1)
        way = np.gradient(fine, axis=0)
        way /= np.linalg.norm(way, axis=1, keepdims=True)
        across = np.stack([-way[:, 1], way[:, 0]], 1) * carving.wide * 0.62
        edges = []
        for s in (-1, 0, 1):
            two = fine + s * across
            p = carving.at + two[:, :1] * carving.right + two[:, 1:] * carving.up + carving.out * 9
            for _ in range(90):
                d = far(p)
                p = p - carving.out * np.where(d < 0.004, 0, np.clip(0.7 * d, 0, 0.4))[:, None]
            edges.append(p + carving.out * 0.03)
        k = len(fine)
        points = np.concatenate(edges)
        faces = []
        for strip in (0, 1):
            a = np.arange(k - 1) + strip * k
            faces += [np.stack([a, a + 1, a + k], 1), np.stack([a + 1, a + k + 1, a + k], 1)]
        faces = np.concatenate(faces)
        if np.dot(np.cross(points[faces[0, 1]] - points[faces[0, 0]], points[faces[0, 2]] - points[faces[0, 0]]), carving.out) < 0:
            faces = faces[:, ::-1]
        uv = np.stack([np.tile(at / max(at[-1], 1e-6), 3), np.repeat([0.0, 0.5, 1.0], k)], 1)
        colours = np.tile([carving.group / 8, 1.0, 1.0, 1.0], (3 * k, 1))
        skin.add('glow', bone, points, faces, np.tile(carving.out, (3 * k, 1)), uv, colours)
