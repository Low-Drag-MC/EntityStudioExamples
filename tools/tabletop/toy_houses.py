"""What the toys build: everything out of the toy chest."""
import math

from mathutils import Vector

from kit import ball, box, curved, lathe, lerp, loft, paint, place, put, rings, shell, slab, spread, toward, tube
from pieces import arch, block, disc, flag, letters, match, rod, turned

BLOCKS = ('red', 'yellow', 'blue', 'green')


def roof(p, at, r, high, stuff, n=20):
    """A turned cone with a ball on it."""
    with p.one():
        turned(p, at, [(r * 0.92, 0), (r, 0.012), (r, 0.030), (r * 0.80, high * 0.24), (r * 0.52, high * 0.50), (r * 0.22, high * 0.80), (0.018, high * 0.97), (0.0005, high)], stuff, n=n, smooth=38)
        p.add(put(ball(0.030, n=12, m=8), (at[0], at[1], at[2] + high + 0.012)), 'gold', smooth=80)


def lettered(p, at, size, turn, stuff, signs, ink='cream', high=None):
    """A wooden block with a letter on each side: a painted frame, the letter raised in it."""
    h = high or size
    with p.one(), p.at(at, turn):
        block(p, (0, 0, 0), (size, size, h), 'beech', bevel=0.020)
        for i, sign in enumerate(signs):
            with p.at((0, 0, h / 2), (0, 0, 90 * i)):
                f, w = size / 2, size * 0.40
                rim = [(-w, -w * h / size), (w, -w * h / size), (w, w * h / size), (-w, w * h / size)]
                inner = [(x * 0.86, z * 0.86) for x, z in rim]
                loops = []
                for (x, z), (u, v) in zip(rim, inner):
                    loops.append([(x, -f + 0.004, z), (x, -f - 0.008, z), (u, -f - 0.008, v), (u, -f + 0.004, v)])
                p.add(rings(loops, close=True), stuff, smooth=30)
                if sign:
                    p.add(put(letters(sign, size * 0.78, 0.016), (0, -f - 0.002, -0.012)), stuff, smooth=30)


def keep(p):
    block(p, (0, 0, 0), (1.80, 1.80, 0.050), 'felt', bevel=0.012)
    ground = 0.050
    # ---- four towers of cylinders
    for i, (sx, sy) in enumerate(((1, -1), (1, 1), (-1, 1), (-1, -1))):
        x, y = 0.690 * sx, 0.690 * sy
        a, b, c = BLOCKS[i % 4], BLOCKS[(i + 2) % 4], 'beech'
        disc(p, (x, y, ground), 0.185, 0.110, 'beech', n=22)
        disc(p, (x, y, ground + 0.110), 0.155, 0.330, a, n=20)
        disc(p, (x, y, ground + 0.440), 0.172, 0.060, 'cream', n=22)
        disc(p, (x, y, ground + 0.500), 0.150, 0.290, b, n=20)
        disc(p, (x, y, ground + 0.790), 0.180, 0.055, 'beech', n=22)
        roof(p, (x, y, ground + 0.845), 0.205, 0.330, 'red' if sx * sy < 0 else 'blue')
    # ---- walls of blocks between them, notched on top
    for turn in range(4):
        with p.at((0, 0, 0), (0, 0, 90 * turn)):
            if turn == 0:
                # the gate
                with p.one():
                    p.add(put(arch(0.620, 0.470, 0.230, 0.185, 0.170), (0, -0.720, ground)), 'yellow', bevel=0.010, smooth=30)
                    p.add(put(arch(0.460, 0.350, 0.010, 0.185, 0.170), (0, -0.836, ground)), 'red', smooth=30)
                for s in (1, -1):
                    with p.one():
                        door = [(0, 0), (0.176, 0), (0.176, 0.168)] + [(0.176 * math.cos(a), 0.168 + 0.176 * math.sin(a)) for a in spread(0, math.pi / 2, 6)][1:]
                        with p.at((-0.176 * s, -0.745, ground), (0, 0, 32 * s)):
                            p.add(slab([(s * u, v) for u, v in door], 0.030), 'oak', bevel=0.004, smooth=30)
                            for z in (0.070, 0.210):
                                p.add(put(box(0.130, 0.006, 0.022), (s * 0.080, -0.018, z)), 'iron', smooth=30)
                            p.add(put(ball(0.012, n=8, m=6), (s * 0.140, -0.024, 0.140)), 'gold', smooth=80)
                block(p, (-0.415, -0.720, ground), (0.170, 0.170, 0.235), 'blue')
                block(p, (0.415, -0.720, ground), (0.170, 0.170, 0.235), 'green')
                block(p, (-0.415, -0.720, ground + 0.235), (0.170, 0.170, 0.235), 'beech')
                block(p, (0.415, -0.720, ground + 0.235), (0.170, 0.170, 0.235), 'beech')
            else:
                for k, x in enumerate((-0.385, 0.0, 0.385)):
                    block(p, (x, -0.720, ground), (0.372, 0.170, 0.235), BLOCKS[(k + turn) % 4])
                for k, x in enumerate((-0.450, -0.150, 0.150, 0.450)):
                    block(p, (x, -0.720, ground + 0.235), (0.288 if abs(x) < 0.3 else 0.250, 0.170, 0.235), ('beech', BLOCKS[(k + turn + 1) % 4])[k % 2])
            for k, x in enumerate((-0.400, -0.133, 0.133, 0.400)):
                block(p, (x, -0.720, ground + 0.470), (0.130, 0.170, 0.095), 'cream' if k % 2 else 'red')
    # ---- the middle: a house of large blocks with a clock on it
    block(p, (0, 0.080, ground), (0.800, 0.720, 0.420), 'beech', bevel=0.020)
    for x in (-0.250, 0.0, 0.250):
        with p.one():
            p.add(put(arch(0.150, 0.230, 0.030, 0.048, 0.120, 8), (x, -0.290, ground + 0.110)), 'blue', bevel=0.004, smooth=30)
            p.add(put(box(0.098, 0.010, 0.170), (x, -0.284, ground + 0.110)), 'glowing', smooth=30)
    block(p, (0, 0.080, ground + 0.420), (0.880, 0.800, 0.055), 'red')
    block(p, (0, 0.080, ground + 0.475), (0.520, 0.480, 0.480), 'yellow', bevel=0.020)
    for s in (1, -1):
        turned(p, (s * 0.345, -0.215, ground + 0.475), [(0.060, 0), (0.066, 0.020), (0.045, 0.050), (0.040, 0.180), (0.052, 0.200), (0.060, 0.230), (0.036, 0.262), (0.0005, 0.270)], 'green', n=14)
        turned(p, (s * 0.345, 0.375, ground + 0.475), [(0.060, 0), (0.066, 0.020), (0.045, 0.050), (0.040, 0.180), (0.052, 0.200), (0.060, 0.230), (0.036, 0.262), (0.0005, 0.270)], 'green', n=14)
    with p.one():
        turned(p, (0, -0.158, ground + 0.735), [(0.150, 0), (0.165, 0.008), (0.165, 0.028), (0.146, 0.036), (0.140, 0.024), (0.0005, 0.024)], 'gold', (90, 0, 0), n=28)
        turned(p, (0, -0.180, ground + 0.735), [(0.141, 0), (0.0005, 0.002)], 'white', (90, 0, 0), n=28)
        for i in range(12):
            a = math.pi / 6 * i
            p.add(put(box(0.010, 0.006, 0.026 if i % 3 else 0.036), (0.112 * math.sin(a), -0.184, ground + 0.735 + 0.112 * math.cos(a) - 0.013), (0, 0, 0)), 'ink', smooth=30)
        p.add(put(slab([(-0.008, -0.02), (0.008, -0.02), (0.004, 0.075), (-0.004, 0.075)], 0.006), (0, -0.188, ground + 0.735), (0, -52, 0)), 'ink', smooth=30)
        p.add(put(slab([(-0.006, -0.02), (0.006, -0.02), (0.003, 0.108), (-0.003, 0.108)], 0.006), (0, -0.192, ground + 0.735), (0, 18, 0)), 'ink', smooth=30)
        p.add(put(ball(0.014, n=10, m=6), (0, -0.194, ground + 0.735)), 'gold', smooth=80)
    block(p, (0, 0.080, ground + 0.955), (0.600, 0.560, 0.050), 'blue')
    with p.one():
        z = ground + 1.005
        p.add(rings([[Vector((sx * w * 0.300, 0.080 + sy * w * 0.280, z + h)) for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1))] for w, h in ((0.98, 0), (0.98, 0.022), (0.05, 0.420))]), 'red', bevel=0.010, smooth=30)
    flag(p, (0, 0.080, ground + 1.400), 0.400, 'red', 0.26, 0.15)


def barracks(p):
    """The box the soldiers came in, open, some of them still in it."""
    wide, deep, high = 1.120, 0.660, 0.400
    y0 = 0.0
    with p.at((0, y0, 0)):
        with p.one():
            block(p, (0, 0, 0), (wide, deep, 0.034), 'red', bevel=0.006)
        for y, turn in ((-deep / 2 + 0.017, 0), (deep / 2 - 0.017, 0)):
            block(p, (0, y, 0.034), (wide, 0.034, high), 'red', bevel=0.006)
        for x in (-wide / 2 + 0.017, wide / 2 - 0.017):
            block(p, (x, 0, 0.034), (0.034, deep - 0.068, high), 'red', bevel=0.006)
        # its label
        with p.one():
            f = -deep / 2 - 0.004
            p.add(put(slab([(-0.480, -0.130), (0.480, -0.130), (0.480, 0.130), (-0.480, 0.130)], 0.008), (0, f, 0.225)), 'paper', smooth=30)
            for a, b in (((-0.460, 0.110), (0.460, 0.118)), ((-0.460, -0.118), (0.460, -0.110))):
                p.add(put(slab([(a[0], a[1]), (b[0], a[1]), (b[0], b[1]), (a[0], b[1])], 0.004), (0, f - 0.005, 0.225)), 'gold', smooth=30)
            p.add(put(letters('TIN  SOLDIERS', 0.128, 0.008), (0, f - 0.006, 0.250)), 'inkRed', smooth=30)
            p.add(put(letters('25  PIECES', 0.062, 0.008), (0, f - 0.006, 0.150)), 'ink', smooth=30)
        # what lies in it: blue satin, with a row of hollows
        with p.one():
            def bed(u, v):
                x, y = (u - 0.5) * (wide - 0.070), (v - 0.5) * (deep - 0.070)
                dip = max(0.0, math.cos(2 * math.pi * (u * 4))) * math.sin(math.pi * v) ** 0.5
                return Vector((x, y, 0.330 - 0.070 * dip + 0.010 * math.sin(9 * u + 5 * v)))
            p.add(shell(bed, spread(0, 1, 33), spread(0, 1, 9), 0.020), 'satin', smooth=70)
        for i, x in enumerate((-0.405, -0.135, 0.135, 0.405)):
            if i == 2:  # he is out already
                continue
            spare(p, (x, 0.010, 0.330), 0.235, 'red' if i else 'blue', 12 if i == 3 else 0)
        # the lid, leaning on it behind
        with p.one(), p.at((0, deep / 2 + 0.215, 0.010), (74, 0, 0)):
            block(p, (0, 0.330, 0), (wide + 0.030, 0.700, 0.026), 'red', bevel=0.006)
            for y in (-0.008, 0.668):
                block(p, (0, y, 0.026), (wide + 0.030, 0.024, 0.080), 'red', bevel=0.004)
            for x in (-wide / 2 - 0.003, wide / 2 + 0.003):
                block(p, (x, 0.330, 0.026), (0.024, 0.650, 0.080), 'red', bevel=0.004)
            p.add(put(box(wide - 0.040, 0.640, 0.006), (0, 0.330, 0.026)), 'paper', smooth=30)
            star(p, (0, 0.330, 0.034), 0.170, 'gold', (-90, 0, 0))
    # ---- a gate before it: two drums and a bar in stripes
    for s in (1, -1):
        drum(p, (s * 0.450, -0.500, 0), 0.115, 0.150)
    with p.one():
        for i in range(8):
            rod(p, (-0.330 + 0.0825 * i, -0.510, 0.175), (-0.2475 + 0.0825 * i, -0.510, 0.175), 0.017, 'white' if i % 2 else 'red', 10)
    flag(p, (0.540, 0.480, 0), 0.980, 'red', 0.24, 0.15, sign=-1)


def star(p, at, r, stuff, turn=(0, 0, 0), thick=0.012):
    points = [((r if i % 2 == 0 else r * 0.42) * math.sin(math.pi * i / 5), (r if i % 2 == 0 else r * 0.42) * math.cos(math.pi * i / 5)) for i in range(10)]
    p.add(put(slab(points, thick), at, turn), stuff, smooth=30)


def spare(p, at, k, coat, lean=0):
    """A soldier without his bones: standing at ease in the box."""
    with p.one(), p.at(at, (lean, 0, 0), scale=k):
        for s in (1, -1):
            p.add(put(lathe([(0.075, 0), (0.080, 0.30), (0.090, 0.70)], 10), (s * 0.105, 0, 0)), 'white', smooth=60)
            p.add(tube([(s * 0.265, 0, 1.13), (s * 0.300, -0.02, 0.90), (s * 0.285, -0.05, 0.68)], [0.080, 0.068, 0.055], 9), coat, smooth=70)
            p.add(put(lathe([(0.095, 0), (0.095, 0.02), (0.050, 0.05), (0.0005, 0.06)], 12), (s * 0.255, 0, 1.13)), 'gold', smooth=60)
        p.add(loft([(0, 0, 0.62, 0.195, 0.150), (0, 0, 0.78, 0.162, 0.125), (0, 0, 1.03, 0.216, 0.152), (0, 0, 1.13, 0.205, 0.138), (0, 0, 1.24, 0.090, 0.088)], 16), coat, smooth=70)
        for s in (1, -1):
            p.add(tube([(s * 0.150, -0.140, 1.12), (0, -0.166, 0.985), (-s * 0.140, -0.110, 0.82)], [0.022] * 3, 5), 'white', smooth=60)
        p.add(paint(put(ball(0.200, 0.195, 0.205, 16, 10), (0, 0, 1.46)), lambda q, n: (0.850, 0.520, 0.340)), 'face', smooth=180)
        for s in (1, -1):
            p.add(put(ball(0.026, 0.016, 0.034, 8, 6), (s * 0.072, -0.184, 1.48)), 'eye', smooth=80)
        p.add(tube([(-0.09, -0.180, 1.415), (0, -0.204, 1.425), (0.09, -0.180, 1.415)], [0.006, 0.024, 0.006], 6), 'hair', smooth=80)
        p.add(put(lathe([(0.190, 0), (0.226, 0.10), (0.228, 0.24), (0.190, 0.40), (0.110, 0.49), (0.0005, 0.51)], 16), (0, 0.012, 1.560)), 'bearskin', smooth=80)


def drum(p, at, r, high):
    with p.one(), p.at(at):
        turned(p, (0, 0, 0), [(r * 0.92, 0), (r * 0.94, high)], 'blue', n=20)
        for z in (0, high - 0.026):
            turned(p, (0, 0, z), [(r, 0), (r * 1.05, 0.006), (r * 1.05, 0.022), (r, 0.028)], 'red', n=20)
        turned(p, (0, 0, high), [(r * 0.97, -0.004), (r * 0.95, 0.004), (0.0005, 0.005)], 'white', n=20)
        n = 10
        for i in range(n):
            a, b = 2 * math.pi * i / n, 2 * math.pi * (i + 0.5) / n
            c = 2 * math.pi * (i + 1) / n
            q = r * 0.97
            p.add(tube([(q * math.cos(a), q * math.sin(a), high - 0.030), (q * math.cos(b), q * math.sin(b), 0.030), (q * math.cos(c), q * math.sin(c), high - 0.030)], [0.006] * 3, 4), 'white', smooth=60)


def workshop(p):
    """A clockwork shed of printed tin."""
    wide, deep = 1.060, 0.840
    block(p, (0, 0, 0), (1.180, 1.000, 0.050), 'oak', bevel=0.010)
    z0, wall, r = 0.050, 0.330, deep / 2
    # ---- the end walls, round above
    round_ = [(r * math.cos(a), wall + 0.52 * r * math.sin(a)) for a in spread(0, math.pi, 13)]
    end = [(-r, 0), (r, 0)] + round_
    for s in (1, -1):
        with p.one():
            p.add(put(slab(end, 0.036), (s * (wide / 2 - 0.018), 0, z0), (0, 0, 90)), 'teal', bevel=0.005, smooth=30)
    block(p, (0, deep / 2 - 0.018, z0), (wide - 0.072, 0.036, wall), 'teal', bevel=0.005)
    # ---- the front: doors that stand open, a light in it, a sign
    with p.one():
        for s in (1, -1):
            block(p, (s * 0.390, -deep / 2 + 0.018, z0), (0.210, 0.036, wall), 'teal', bevel=0.005)
        block(p, (0, -deep / 2 + 0.018, z0 + 0.265), (0.570, 0.036, 0.065), 'teal', bevel=0.004)
    with p.one():
        p.add(put(box(0.560, 0.012, 0.262), (0, 0.060, z0)), 'dark', smooth=30)
        p.add(put(ball(0.045, n=12, m=8), (0.0, -0.240, z0 + 0.240)), 'glowing', smooth=80)
    for s in (1, -1):
        with p.one(), p.at((s * 0.285, -deep / 2, z0), (0, 0, s * 58)):
            block(p, (-s * 0.135, 0, 0), (0.270, 0.022, 0.260), 'orange', bevel=0.004)
            p.add(put(slab([(-0.125, 0.015), (-0.100, 0.015), (0.125, 0.245), (0.100, 0.245)], 0.008), (-s * 0.135, -0.014, 0)), 'cream', smooth=30)
            for z in (0.030, 0.215):
                block(p, (-s * 0.135, -0.014, z), (0.262, 0.008, 0.020), 'cream', bevel=0.002)
    # ---- the roof: ribbed sheets, one after the other
    for i in range(6):
        x0 = -wide / 2 - 0.020 + (wide + 0.040) * i / 6
        with p.one():
            def sheet(u, v, x0=x0):
                a = -0.10 + (math.pi + 0.20) * v
                bulge = 0.014 * abs(math.sin(math.pi * u * 2))
                q = r + 0.016 + bulge
                return Vector((x0 + (wide + 0.040) / 6 * u, q * math.cos(a), z0 + wall + (0.52 * r + 0.014 + bulge) * math.sin(a)))
            p.add(shell(sheet, spread(0, 1, 9), spread(0, 1, 15), 0.012), 'orange' if i % 2 else 'cream', smooth=50)
    # ---- wheels on its front, a chimney, the key in its side
    gear(p, (-0.395, -deep / 2 - 0.030, z0 + 0.250), 0.115, 10, 'brass')
    gear(p, (-0.248, -deep / 2 - 0.030, z0 + 0.395), 0.080, 8, 'tin', 12)
    gear(p, (0.385, -deep / 2 - 0.030, z0 + 0.330), 0.100, 9, 'brass', 6)
    with p.one():
        turned(p, (0.300, 0.150, z0 + 0.480), [(0.072, 0), (0.066, 0.040), (0.062, 0.240), (0.078, 0.255), (0.078, 0.290), (0.056, 0.292), (0.052, 0.200)], 'iron', n=16)
        turned(p, (0.300, 0.150, z0 + 0.800), [(0.100, 0), (0.060, 0.050), (0.0005, 0.070)], 'red', n=16)
        for a in (0.5, 2.6, 4.7):
            rod(p, (0.300 + 0.062 * math.cos(a), 0.150 + 0.062 * math.sin(a), z0 + 0.765), (0.300 + 0.070 * math.cos(a), 0.150 + 0.070 * math.sin(a), z0 + 0.810), 0.006, 'iron', 5)
    with p.one(), p.at((-wide / 2, 0, z0 + 0.300), (0, -90, 0)):
        turned(p, (0, 0, 0), [(0.075, 0), (0.075, 0.018), (0.040, 0.030), (0.026, 0.030), (0.026, 0.110)], 'brass', n=16)
        for s in (1, -1):
            p.add(tube([Vector((0.020 * math.cos(a), s * (0.105 + 0.090 * math.cos(a)), 0.130)) + Vector((0.100 * math.sin(a), 0, 0)) for a in spread(0, 2 * math.pi, 19)], 0.020, 7), 'brass', smooth=80)
        p.add(put(ball(0.034, n=10, m=7), (0, 0, 0.128)), 'brass', smooth=80)
    # a cannon's barrel that waits to be put on wheels
    with p.one():
        turned(p, (0.400, -0.340, z0 + 0.060), [(0.0005, -0.150), (0.050, -0.130), (0.054, -0.080), (0.046, 0.080), (0.040, 0.150), (0.050, 0.170), (0.034, 0.172), (0.030, 0.110), (0.0005, 0.108)], 'brass', (90, 0, 24), n=16)
        for y in (-0.050, 0.070):
            block(p, (0.400 + 0.41 * y, -0.340 + y, z0), (0.120, 0.035, 0.036), 'beech', (0, 0, 24), bevel=0.004)


def gear(p, at, r, teeth, stuff, off=0.0):
    n = teeth * 4
    outline = []
    for i in range(n):
        a = 2 * math.pi * i / n + math.radians(off)
        q = r if i % 4 in (0, 1) else r * 0.80
        outline.append((q * math.sin(a), q * math.cos(a)))
    with p.one():
        p.add(put(slab(outline, 0.028), at), stuff, bevel=0.003, smooth=30)
        turned(p, (at[0], at[1] - 0.014, at[2]), [(r * 0.55, 0), (r * 0.52, 0.006), (r * 0.30, 0.006), (r * 0.28, 0.020), (0.0005, 0.024)], 'iron', (90, 0, 0), n=16)


def tower(p):
    lettered(p, (0, 0, 0), 0.500, (0, 0, 4), 'red', 'ABCD', high=0.440)
    lettered(p, (0.010, 0, 0.440), 0.440, (0, 0, -11), 'blue', 'TOYS', high=0.400)
    lettered(p, (0, 0.006, 0.840), 0.390, (0, 0, 9), 'green', '1234', high=0.350)
    disc(p, (0, 0, 1.190), 0.290, 0.050, 'yellow', n=28)
    for i in range(8):
        a = 2 * math.pi * (i + 0.5) / 8
        turned(p, (0.248 * math.cos(a), 0.248 * math.sin(a), 1.240), [(0.030, 0), (0.032, 0.010), (0.018, 0.035), (0.030, 0.070), (0.020, 0.098), (0.0005, 0.106)], 'red', n=10)
    # a spring gun that turns nowhere, and a flag
    with p.one():
        turned(p, (0, 0, 1.240), [(0.070, 0), (0.060, 0.020), (0.030, 0.040), (0.026, 0.090)], 'iron', n=14)
        turned(p, (0, 0.060, 1.350), [(0.0005, -0.030), (0.045, -0.022), (0.048, 0.060), (0.036, 0.075), (0.034, 0.300), (0.044, 0.315), (0.030, 0.318), (0.026, 0.240), (0.0005, 0.238)], 'brass', (82, 0, 0), n=14)
    flag(p, (-0.050, 0.170, 1.240), 0.300, 'red', 0.16, 0.10)


def supply(p):
    """A doll's bed, made for eight."""
    wide, deep = 0.560, 0.680
    for s in (1, -1):
        block(p, (s * (wide / 2 + 0.004), 0, 0.080), (0.030, deep, 0.080), 'white', bevel=0.006)
        for y, h in ((deep / 2, 0.400), (-deep / 2, 0.235)):
            turned(p, (s * (wide / 2 + 0.004), y, 0), [(0.024, 0), (0.030, 0.012), (0.022, 0.040), (0.026, 0.080), (0.026, h - 0.070), (0.018, h - 0.045), (0.034, h - 0.015), (0.022, h + 0.014), (0.0005, h + 0.020)], 'white', n=12)
    for y, h, name in ((deep / 2, 0.360, 'head'), (-deep / 2, 0.195, 'foot')):
        with p.one():
            top = [(wide / 2 * math.cos(a), h - 0.070 + 0.070 * math.sin(a)) for a in spread(0, math.pi, 13)]
            p.add(put(slab([(-wide / 2, 0.080), (wide / 2, 0.080)] + top, 0.024), (0, y, 0)), 'white', bevel=0.005, smooth=30)
            if name == 'head':
                heart = [(0.055 * 0.0625 * 16 * math.sin(a) ** 3, 0.055 * 0.0625 * (13 * math.cos(a) - 5 * math.cos(2 * a) - 2 * math.cos(3 * a) - math.cos(4 * a))) for a in spread(0, 2 * math.pi, 25)[:-1]]
                p.add(put(slab(heart, 0.012), (0, y - 0.014, 0.270)), 'pink', smooth=30)
    block(p, (0, 0, 0.120), (wide - 0.020, deep - 0.030, 0.080), 'wool', bevel=0.020, segments=2)
    with p.one():
        def pillow(s):
            def of(u, v):
                a, b = 2 * u - 1, 2 * v - 1
                puff = (1 - abs(a) ** 2.6) ** 0.6 * (1 - abs(b) ** 2.6) ** 0.6
                return a, b, puff
            loops = []
            for v in spread(0.02, 0.98, 9):
                row = []
                for u in spread(0.02, 0.98, 11):
                    a, b, k = of(u, v)
                    row.append(Vector((a * 0.200, 0.230 + b * 0.080, 0.215 + s * 0.045 * k)))
                loops.append(row)
            return loops
        up, low = pillow(1), pillow(-1)
        p.add(rings([a + list(reversed(b)) for a, b in zip(up, low)]), 'white', smooth=80)
    # ---- the quilt, in patches
    n, m = 5, 5
    dyes = ('pink', 'mint', 'paper', 'satin', 'cream')

    def quilt(u, v):
        x = (u - 0.5) * 2
        side = max(abs(x) - 0.86, 0) / 0.14
        y = 0.125 - 0.455 * v
        z = 0.232 - 0.075 * side ** 1.4 + 0.010 * math.cos(math.pi * 2 * u * n) * -1 * 0.5 + 0.010 * math.cos(math.pi * 2 * v * m) * -0.5
        return Vector((x * (wide / 2 + 0.030), y, z))
    with p.one():
        for i in range(n):
            for j in range(m):
                p.add(shell(lambda u, v: quilt((i + u) / n, (j + v) / m), spread(0, 1, 6), spread(0, 1, 6), 0.020), dyes[(i * 2 + j) % 5], smooth=80)
    # who sleeps there
    with p.one(), p.at((0.050, 0.205, 0.285), (-62, 0, 12), scale=0.205):
        p.add(paint(put(ball(0.200, 0.195, 0.205, 16, 10), (0, 0, 0)), lambda q, k: (0.850, 0.520, 0.340)), 'face', smooth=180)
        p.add(put(lathe([(0.205, 0.02), (0.215, 0.06), (0.150, 0.22), (0.060, 0.40), (0.020, 0.52)], 14), (0, 0.03, 0.03), (-14, 0, 0)), 'red', smooth=80)
        p.add(put(ball(0.055, n=10, m=7), (0, 0.170, 0.560)), 'wool', smooth=80)
        for s in (1, -1):
            p.add(tube([(s * 0.110, -0.170, 0.010), (s * 0.072, -0.188, -0.008), (s * 0.034, -0.188, 0.010)], [0.008, 0.012, 0.008], 5), 'eye', smooth=80)


ALL = {'toys_keep': keep, 'toys_barracks': barracks, 'toys_workshop': workshop, 'toys_tower': tower, 'toys_supply': supply}
