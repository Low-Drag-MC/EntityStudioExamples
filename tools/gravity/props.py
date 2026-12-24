"""What stands and hangs in the packing room, one picture for all of it."""
import math

import bmesh
from mathutils import Matrix, Vector

import kit
from kit import ball, bent, box, curved, dye, glazed, lathe, place, put, rings, spun, toward, tube
import vase  # and the looks of china

SCALE = 0.8
dye('pine', (0.46, 0.27, 0.125), vein=(0.27, 0.135, 0.055), edge=(0.68, 0.47, 0.26), dirt=(0.08, 0.040, 0.018), rough=0.72, kind='wood', scale=1.6, bump=0.30, wear=0.8, round=0.008)
dye('batten', (0.36, 0.20, 0.090), vein=(0.20, 0.10, 0.042), edge=(0.60, 0.39, 0.20), dirt=(0.06, 0.030, 0.014), rough=0.70, kind='wood', scale=1.6, bump=0.30, wear=0.8, round=0.008)
dye('straw', (0.62, 0.46, 0.17), vein=(0.44, 0.30, 0.09), edge=(0.82, 0.68, 0.34), rough=0.85, bump=0.2)
dye('cinnabar', (0.50, 0.022, 0.014), vein=(0.34, 0.012, 0.008), edge=(0.80, 0.14, 0.07), dirt=(0.06, 0.003, 0.003), rough=0.18, bump=0.08, wear=0.45, round=0.008)
dye('hemp', (0.50, 0.36, 0.18), vein=(0.34, 0.22, 0.10), rough=0.9, bump=0.4)
dye('silk', (0.62, 0.028, 0.022), vein=(0.34, 0.012, 0.012), edge=(0.90, 0.16, 0.08), dirt=(0.12, 0.004, 0.006), rough=0.62, kind='cloth', scale=0.35, bump=0.25)


def stamp(of, image, at, right, up, **more):
    return dict(of=of, image=image, at=at, right=right, up=up, **more)


H = 0.45
kit.LOOKS['pine']['prints'] = [
    stamp('crate', 'stencil_up', (0, -H, 0), (0.60, 0, 0), (0, 0, 0.60)), stamp('crate', 'stencil_up', (0, H, 0), (-0.60, 0, 0), (0, 0, 0.60)),
    stamp('crate', 'stencil_fragile', (H, 0, 0), (0, 0.60, 0), (0, 0, 0.60)), stamp('crate', 'stencil_fragile', (-H, 0, 0), (0, -0.60, 0), (0, 0, 0.60)),
    stamp('crate', 'stencil_number', (0, 0, H), (0.62, 0, 0), (0, 0.31, 0))]


def crate(parts):
    """0.9 blocks each way, its middle the origin."""
    inner, board = 0.425, 0.022
    # four boards a side, a finger's breadth of dark between them
    parts.add(put(box(0.80, 0.80, 0.80), (0, 0, -0.40)), 'soot', 'root')
    turns = [((0, 0, 0), False), ((0, 0, 90), False), ((0, 0, 180), False), ((0, 0, 270), False), ((-90, 0, 0), True), ((90, 0, 0), True)]
    for k, (rot, flat) in enumerate(turns):
        turn = place((0, 0, 0), rot)
        for i in range(4):
            x = (i - 1.5) * 0.2085
            wide = 0.2035 + 0.003 * ((i * 7 + k * 3) % 3 - 1)
            # its grain runs along its own z
            parts.add(kit.moved(put(box(wide, board, 0.836), (x, -inner + 0.002 * ((i + k) % 3), -0.418)), turn), 'pine', 'root', bevel=0.004)
    # battens along the edges, and one across each side's boards behind the print
    e, w, t = 0.45, 0.088, 0.034
    for s in (1, -1):
        for r in (1, -1):
            parts.add(put(box(w, w, 0.90), (s * (e - w / 2), r * (e - w / 2), -0.45)), 'batten', 'root', bevel=0.007)
            parts.add(kit.moved(put(box(w, w, 0.90 - 2 * w), (0, 0, -0.45 + w)), Matrix.Translation((0, s * (e - w / 2), r * (e - w / 2))) @ Matrix.Rotation(math.radians(90), 4, 'Y')), 'batten', 'root', bevel=0.007)
            parts.add(kit.moved(put(box(w, w, 0.90 - 2 * w), (0, 0, -0.45 + w)), Matrix.Translation((s * (e - w / 2), 0, r * (e - w / 2))) @ Matrix.Rotation(math.radians(90), 4, 'X')), 'batten', 'root', bevel=0.007)
    # corner irons
    for sx in (1, -1):
        for sy in (1, -1):
            for sz in (1, -1):
                at = Matrix.Translation((sx * e, sy * e, sz * e)) @ Matrix.Diagonal((sx, sy, sz, 1))
                for iron in (put(box(0.125, 0.125, 0.007), (-0.0605, -0.0605, -0.004)), put(box(0.007, 0.125, 0.125), (-0.0005, -0.0605, -0.123)), put(box(0.125, 0.007, 0.125), (-0.0605, -0.0005, -0.123))):
                    parts.add(kit.moved(iron, at), 'brass', 'root', bevel=0.002)
                parts.add(kit.moved(put(ball(0.011, 0.011, 0.006, 8, 5), (-0.085, -0.035, 0.003)), at), 'iron', 'root')
                parts.add(kit.moved(put(ball(0.011, 0.006, 0.011, 8, 5), (-0.035, 0.003, -0.085)), at), 'iron', 'root')
                parts.add(kit.moved(put(ball(0.006, 0.011, 0.011, 8, 5), (0.003, -0.085, -0.035)), at), 'iron', 'root')
    # straw between the boards
    for k in range(34):
        r = parts.rng
        side = r.randrange(4)
        x, z = (r.randrange(3) - 1) * 0.2085 + r.uniform(-0.006, 0.006), r.uniform(-0.32, 0.32)
        long, tilt = r.uniform(0.03, 0.075), r.uniform(-70, 70)
        blade = put(box(0.0045, 0.0045, long, 0.4), (0, 0, 0), (90, 0, 0))
        parts.add(kit.moved(blade, place((0, 0, 0), (0, 0, 90 * side)) @ place((x, -0.425, z), (tilt, 0, r.uniform(-25, 25)))), 'straw', 'root')


def barrel(parts):
    """A drum of fireworks, a block high, its middle the origin."""
    side = curved([(0.300, 0.470), (0.322, 0.440), (0.345, 0.280), (0.355, 0.0), (0.345, -0.280), (0.322, -0.440), (0.300, -0.470)], 2)
    ribbed = lathe([(r, z) for r, z in reversed(side)], 40)
    parts.add(ribbed, 'cinnabar', 'root')
    for s in (1, -1):
        for z, r in ((0.455, 0.322), (0.235, 0.349)):
            parts.add(lathe([(r - 0.012, s * z - 0.024), (r + 0.004, s * z - 0.024), (r + 0.009, s * z - 0.016), (r + 0.009, s * z + 0.016), (r + 0.004, s * z + 0.024), (r - 0.012, s * z + 0.024)], 40), 'brass', 'root')
            for k in range(14):
                a = 2 * math.pi * k / 14
                parts.add(put(ball(0.010, 0.010, 0.010, 8, 5), ((r + 0.009) * math.cos(a), (r + 0.009) * math.sin(a), s * z)), 'gold', 'root')
        # paper pasted over its heads, tied with cord
        head = curved([(0.0, 0.485), (0.12, 0.487), (0.26, 0.482), (0.304, 0.468), (0.306, 0.455)], 2)
        parts.add(lathe([(r, s * z) for r, z in head], 32), 'parchment', 'root')
        parts.add(lathe([(0.292, s * 0.486 - 0.007), (0.306, s * 0.486 - 0.007), (0.310, s * 0.486), (0.306, s * 0.486 + 0.007), (0.292, s * 0.486 + 0.007)], 32), 'hemp', 'root')
    # its belt: eight suns, of thin gold
    for k in range(4):
        a = 2 * math.pi * k / 4
        at = Matrix.Rotation(a, 4, 'Z') @ Matrix.Translation((0, -0.3545, 0)) @ Matrix.Rotation(math.radians(90), 4, 'X')
        rays = []
        for j in range(32):
            b = 2 * math.pi * j / 32
            r = 0.118 if j % 2 == 0 else 0.070
            rays.append((r * math.cos(b), r * math.sin(b)))
        star = rings([[(x, y, -0.010 - 0.9 * x * x) for x, y in rays], [(x * 0.97, y * 0.97, 0.004 - 1.4 * x * x) for x, y in rays]])
        parts.add(kit.moved(star, at), 'gold', 'root', smooth=20)
        parts.add(kit.moved(lathe([(0.0, 0.004), (0.050, 0.003), (0.054, 0.007), (0.048, 0.012), (0.0, 0.013)], 24), at), 'cinnabar', 'root')
        for j in range(8):
            b = 2 * math.pi * j / 8
            parts.add(kit.moved(put(ball(0.0085, 0.0085, 0.006, 8, 5), (0.034 * math.cos(b), 0.034 * math.sin(b), 0.013)), at), 'gold', 'root')
        parts.add(kit.moved(put(ball(0.013, 0.013, 0.008, 10, 6), (0, 0, 0.014)), at), 'gold', 'root')
    parts.add(put(lathe(curved([(0.0, 0.0), (0.050, 0.0), (0.052, 0.010), (0.030, 0.022), (0.016, 0.040), (0.0, 0.040)], 2), 20), (0, 0, 0.482)), 'brass', 'root')
    fuse_line = [(0, 0, 0.51), (0.004, -0.006, 0.545), (0.022, -0.012, 0.585), (0.055, -0.010, 0.605), (0.090, 0.004, 0.595), (0.112, 0.014, 0.622)]
    parts.add(tube(fuse_line, 0.0085, 7), 'hemp', 'root')


dye('parchment', (0.70, 0.56, 0.36), vein=(0.52, 0.38, 0.22), edge=(0.86, 0.76, 0.56), dirt=(0.26, 0.15, 0.07), rough=0.75, bump=0.2)


def lantern(parts):
    """It hangs from the origin: what is round its light, in brass, and a tassel under it."""
    parts.add(lathe(curved([(0.012, -0.030), (0.030, -0.034), (0.040, -0.050), (0.100, -0.062), (0.128, -0.080), (0.132, -0.094), (0.118, -0.098), (0.0, -0.096)], 2), 28), 'brass', 'root')
    parts.add(lathe(curved([(0.0, -0.404), (0.110, -0.402), (0.124, -0.408), (0.120, -0.424), (0.070, -0.440), (0.030, -0.452), (0.022, -0.476), (0.0, -0.480)], 2), 28), 'brass', 'root')
    ring_ = [(0, 0.020 * math.cos(a), -0.018 + 0.020 * math.sin(a)) for a in (2 * math.pi * i / 16 for i in range(17))]
    parts.add(tube(ring_, 0.0045, 7), 'gold', 'root')
    for k in range(8):
        a = 2 * math.pi * k / 8
        rib = [(r * math.cos(a), r * math.sin(a), z) for r, z in curved([(0.124, -0.090), (0.196, -0.150), (0.222, -0.250), (0.196, -0.350), (0.120, -0.412)], 3)]
        parts.add(tube(rib, 0.0055, 6), 'gold', 'root')
    parts.add(lathe([(0.219, -0.258), (0.227, -0.258), (0.229, -0.250), (0.227, -0.242), (0.219, -0.242)], 36), 'gold', 'root')
    parts.add(put(ball(0.030, 0.030, 0.026, 14, 8), (0, 0, -0.498)), 'jade', 'root')
    parts.add(lathe(curved([(0.0, -0.520), (0.026, -0.522), (0.030, -0.540), (0.024, -0.560), (0.032, -0.575)], 2), 16), 'silk', 'root')
    for k in range(18):
        a, r = 2 * math.pi * k / 18, 0.024 if k % 2 else 0.014
        x, y = r * math.cos(a), r * math.sin(a)
        parts.add(tube([(x, y, -0.565), (x * 1.35, y * 1.35, -0.66), (x * 1.25, y * 1.25, -0.80 - 0.012 * (k % 3))], [0.0068, 0.0076, 0.0036], 5), 'silk', 'root')


dye('jade', (0.12, 0.42, 0.24), vein=(0.06, 0.28, 0.15), edge=(0.45, 0.75, 0.55), rough=0.14, bump=0.05)


def globe(parts):
    """The lantern's light: painted china, thin enough to shine through."""
    parts.add(spun(curved([(0.112, -0.094), (0.186, -0.150), (0.212, -0.250), (0.186, -0.350), (0.112, -0.408)], 5), 40), 'pot', 'root')


def cap(parts):
    """A corner of the room bound in brass. The corner is the origin, and the room lies along +x, +y and +z."""
    n = 10
    # a flower of three plates, one on each side
    for rot in range(3):
        outline = []
        for i in range(n * 3 + 1):
            a = math.radians(90) * i / (n * 3)
            r = 0.78 + 0.07 * abs(math.cos(3 * a + math.radians(90)))
            outline.append((r * math.cos(a), r * math.sin(a)))
        outline = [(0.02, 0.02)] + outline
        plate = rings([[(x, y, 0.004) for x, y in outline], [(x, y, 0.050) for x, y in outline]])
        turn = Matrix(((0, 1, 0, 0), (0, 0, 1, 0), (1, 0, 0, 0), (0, 0, 0, 1)))
        m = Matrix.Identity(4)
        for _ in range(rot):
            m = turn @ m
        parts.add(kit.moved(plate, m), 'brass', 'root', bevel=0.012)
        inner = rings([[(0.86 * x, 0.86 * y, 0.050) for x, y in outline], [(0.80 * x + 0.02, 0.80 * y + 0.02, 0.066) for x, y in outline]])
        parts.add(kit.moved(inner, m), 'cinnabar', 'root', bevel=0.006)
        for i in range(5):
            a = math.radians(9 + 18 * i)
            parts.add(kit.moved(put(ball(0.030, 0.030, 0.022, 12, 7), (0.735 * math.cos(a), 0.735 * math.sin(a), 0.052)), m), 'gold', 'root')
        for i in range(3):
            a = math.radians(18 + 27 * i)
            c = Vector((0.45 * math.cos(a), 0.45 * math.sin(a), 0.066))
            for j in range(5):
                b = 2 * math.pi * j / 5 + a
                parts.add(kit.moved(put(ball(0.036, 0.036, 0.016, 12, 6), c + Vector((0.046 * math.cos(b), 0.046 * math.sin(b), 0))), m), 'gold', 'root')
            parts.add(kit.moved(put(ball(0.024, 0.024, 0.024, 10, 6), c + Vector((0, 0, 0.006))), m), 'ruby', 'root')
    ring_ = Matrix.Translation((0.30, 0.30, 0.30)) @ Vector((1, 1, 1)).to_track_quat('Z', 'Y').to_matrix().to_4x4()
    parts.add(kit.moved(lathe(curved([(0.0, -0.16), (0.16, -0.14), (0.15, -0.05), (0.08, 0.0), (0.05, 0.04), (0.0, 0.05)], 2), 24), ring_), 'brass', 'root')
    hook = [ring_ @ Vector((0.05 * math.sin(a), 0, 0.085 - 0.05 * math.cos(a))) for a in (2 * math.pi * i / 16 for i in range(17))]
    parts.add(tube(hook, 0.013, 8), 'gold', 'root')


def fittings(parts):
    """The brass on a block of three by three by one, its middle the origin."""
    for sx in (1, -1):
        for sy in (1, -1):
            for sz in (1, -1):
                at = Matrix.Translation((sx * 1.5, sy * 1.5, sz * 0.5)) @ Matrix.Diagonal((sx, sy, sz, 1))
                shape = [(0.012, 0.012), (-0.34, 0.012), (-0.36, -0.03), (-0.31, -0.06), (-0.27, -0.12), (-0.20, -0.13), (-0.16, -0.16), (-0.13, -0.20), (-0.12, -0.27), (-0.06, -0.31), (-0.03, -0.36), (0.012, -0.34)]
                parts.add(kit.moved(rings([[(x, y, -0.02) for x, y in shape], [(x, y, 0.014) for x, y in shape]]), at), 'brass', 'root', bevel=0.004)
                tall = [(0.012, 0.012), (-0.30, 0.012), (-0.27, -0.05), (-0.18, -0.08), (-0.10, -0.12), (-0.07, -0.20), (0.012, -0.24)]
                parts.add(kit.moved(rings([[(x, -0.02, z) for x, z in tall], [(x, 0.014, z) for x, z in tall]]), at), 'brass', 'root', bevel=0.004)
                parts.add(kit.moved(rings([[(-0.02, x, z) for x, z in tall], [(0.014, x, z) for x, z in tall]]), at), 'brass', 'root', bevel=0.004)
                for p in ((-0.07, -0.07, 0.014), (-0.25, -0.045, 0.014), (-0.045, -0.25, 0.014), (-0.05, 0.014, -0.06), (-0.21, 0.014, -0.035), (0.014, -0.05, -0.06), (0.014, -0.21, -0.035)):
                    parts.add(kit.moved(put(ball(0.018, 0.018, 0.018, 10, 6), p), at), 'gold', 'root')


def frame(parts):
    """What holds a panel: 2.6 blocks each way, standing on z = 0."""
    half = 1.30
    profile = [(half, 0.0), (half, 0.050), (half - 0.030, 0.082), (half - 0.075, 0.090), (half - 0.110, 0.070), (half - 0.135, 0.070), (half - 0.160, 0.050), (half - 0.160, 0.0)]
    corner = 0.16
    loops = []
    for r, z in profile:
        loop = []
        for q, (sx, sy) in enumerate(((1, 1), (-1, 1), (-1, -1), (1, -1))):
            for i in range(7):
                a = math.radians(90 * q + 15 * i)
                rr = max(corner - (half - r), 0.01)
                loop.append((sx * (r - rr) + rr * math.cos(a), sy * (r - rr) + rr * math.sin(a), z))
        loops.append(loop)
    parts.add(rings(loops, close=True), 'brass', 'root', smooth=40)
    for q in range(4):
        turn = Matrix.Rotation(math.radians(90 * q), 4, 'Z')
        for i in range(-3, 4):
            parts.add(kit.moved(put(ball(0.021, 0.021, 0.016, 10, 6), (i * 0.36, -(half - 0.052), 0.088)), turn), 'gold', 'root')
        # a clasp in the middle of each side
        clasp = [(-0.17, 0.0), (-0.13, 0.05), (-0.06, 0.055), (0.0, 0.10), (0.06, 0.055), (0.13, 0.05), (0.17, 0.0), (0.12, -0.035), (0.0, -0.045), (-0.12, -0.035)]
        parts.add(kit.moved(rings([[(x, -(half - 0.150) + y, 0.066) for x, y in clasp], [(x * 0.94, -(half - 0.150) + y * 0.94, 0.098) for x, y in clasp]]), turn), 'gold', 'root', bevel=0.004)
        parts.add(kit.moved(put(ball(0.024, 0.024, 0.018, 12, 7), (0, -(half - 0.170), 0.098)), turn), 'ruby', 'root')


def door(parts):
    """The door in the crate's side: a frame, two leaves of boards and the rings to pull. It stands on the origin and faces -y."""
    for s in (1, -1):
        parts.add(put(box(0.24, 0.22, 3.05), (s * 1.32, -0.02, 0)), 'batten', 'root', bevel=0.02)
        for i in range(4):
            x = s * (0.150 + 0.292 * i)
            parts.add(put(box(0.284, 0.09, 2.80), (x, 0.05, 0.02)), 'pine', 'root', bevel=0.012)
        for z in (0.55, 2.25):
            parts.add(put(box(1.06, 0.03, 0.15), (s * 0.60, -0.012, z)), 'brass', 'root', bevel=0.008)
            for i in range(4):
                parts.add(put(ball(0.030, 0.020, 0.030, 12, 7), (s * (0.150 + 0.292 * i), -0.030, z + 0.075)), 'iron', 'root')
        parts.add(put(lathe(curved([(0.0, 0.060), (0.03, 0.058), (0.07, 0.035), (0.10, 0.012), (0.11, 0.0)], 2), 24), (s * 0.20, -0.005, 1.42), (90, 0, 0)), 'brass', 'root')
        ring_ = [(s * 0.20 + 0.085 * math.sin(a), -0.060 - 0.012 * (1 - math.cos(a)), 1.33 + 0.085 * math.cos(a)) for a in (2 * math.pi * i / 22 for i in range(23))]
        parts.add(tube(ring_, 0.014, 8), 'gold', 'root')
    parts.add(put(box(3.20, 0.26, 0.26), (0, -0.03, 2.92)), 'batten', 'root', bevel=0.02)
    parts.add(put(box(3.50, 0.34, 0.12, 0.97), (0, -0.03, 3.18)), 'cinnabar', 'root', bevel=0.02)


NODES = {'crate': crate, 'barrel': barrel, 'lantern': lantern, 'globe': globe, 'cap': cap, 'fittings': fittings, 'frame': frame, 'door': door}


def pose(o, kit, folder):
    places = {'crate': ((-2.3, 0, 0.45), 20), 'barrel': ((-1.1, 0, 0.5), 10), 'lantern': ((0.0, 0, 1.15), 0), 'globe': ((0.0, 0, 1.15), 0), 'cap': ((0.7, 0, 0.0), -90),
              'fittings': ((3.4, 1.5, 1.6), 0), 'frame': ((0, 4, 1.4), 0), 'door': ((-3.4, 4, 0), 0)}
    for name, (at, turn) in places.items():
        o[name].matrix_world = place(at, (0 if name not in ('frame', 'fittings') else 90, 0, turn))
    kit.shoot(f'{folder}/view_far.png', (0.4, -6.4, 2.3), (0, 0.4, 0.85), 34, (1600, 900), 48)
    kit.shoot(f'{folder}/view_near.png', (-1.7, -2.6, 1.3), (-1.6, 0, 0.5), 45, (1200, 800), 48)
