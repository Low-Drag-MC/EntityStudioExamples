"""What is painted on the china and on the tiles: flowers, vines, clouds, waves and borders."""
import math

import numpy as np

from brush import TAU, arc, curve, spiral, turned


def petal(sheet, root, angle, long, wide, lobes=3, wash=0.28, line=0.92, pen=1.6, veins=3, gold=0.0, point=0.0):
    """One petal from its root outwards, its end in lobes, or in a point."""
    sides = []
    for t in np.linspace(0, 1, 9):
        sides.append((long * 0.80 * t, wide * 0.5 * math.sin(math.pi * min(1, 0.10 + 0.62 * t)) ** 1.1))
    end = []
    steps = max(24, 9 * lobes)
    for i in range(1, steps):
        u = i / steps
        a = math.pi * (0.5 - u)
        wave = abs(math.sin(math.pi * lobes * u)) ** 0.7
        reach = 0.80 + 0.20 * math.cos(a) * (0.72 + 0.28 * wave) + point * math.cos(a) ** 14
        end.append((long * reach, sides[-1][1] * math.sin(a) * (0.93 + 0.10 * wave)))
    shape = sides + end + [(x, -y) for x, y in reversed(sides)]
    sheet.shape(turned(shape, angle, root), wash, line, pen, gold)
    for k in range(veins):
        y = (k - (veins - 1) / 2) / max(1, veins) * wide * 0.52
        inner = curve([(long * 0.18, y * 0.30), (long * 0.45, y * 0.80), (long * (0.74 - 0.10 * abs(k - (veins - 1) / 2)), y)], 6)
        sheet.stroke(turned(inner, angle, root), pen * 0.75, pen * 0.25, 0.62)


def peony(sheet, at, r, turn=0.0, wash=0.30, pen=None, gold=0.6):
    pen = pen or r * 0.028
    rings = ((9, 1.00, 0.72, 3), (8, 0.76, 0.60, 3), (6, 0.53, 0.50, 2), (5, 0.33, 0.36, 1))
    for i, (count, reach, wide, lobes) in enumerate(rings):
        for k in range(count):
            a = turn + TAU * (k + 0.5 * (i % 2)) / count
            petal(sheet, at, a, r * reach, r * wide, lobes, wash * (0.75 + 0.30 * i), 0.92, pen, 3 if i < 2 else 1)
    sheet.shape(arc(at, r * 0.115, 0, TAU, 20)[:-1], 0.10, 0.9, pen, gold)
    for k in range(7):
        a = turn + TAU * k / 7
        sheet.dot((at[0] + r * 0.17 * math.cos(a), at[1] + r * 0.17 * math.sin(a)), r * 0.022, 0.95)


def lotus(sheet, at, r, up=-math.pi / 2, wash=0.30, pen=None, gold=0.7):
    """A lotus from its side, open."""
    pen = pen or r * 0.032
    for spread, long, wide in ((1.42, 0.92, 0.36), (1.05, 1.00, 0.40), (0.66, 1.04, 0.42), (0.28, 1.06, 0.42)):
        for s in (1, -1):
            petal(sheet, at, up + s * spread, r * long, r * wide, 1, wash * (0.8 + 0.4 * (1.42 - spread)), 0.92, pen, 1, point=0.22)
    petal(sheet, at, up, r * 0.96, r * 0.46, 1, wash * 0.9, 0.92, pen, 3, point=0.22)
    for s in (1, -1):
        petal(sheet, at, up + s * 1.95, r * 0.50, r * 0.26, 1, wash * 1.7, 0.92, pen, 1, point=0.2)
    sheet.shape(arc(at, r * 0.15, 0, TAU, 18)[:-1], 0.2, 0.9, pen, gold)


def plum(sheet, at, r, turn=0.0, wash=0.10, pen=None, gold=0.8):
    pen = pen or r * 0.07
    for k in range(5):
        a = turn + TAU * k / 5
        middle = (at[0] + r * 0.55 * math.cos(a), at[1] + r * 0.55 * math.sin(a))
        sheet.shape(arc(middle, r * 0.44, 0, TAU, 24)[:-1], wash, 0.9, pen)
    for k in range(10):
        a = turn + TAU * (k + 0.5) / 10
        out = r * (0.50 if k % 2 else 0.62)
        end = (at[0] + out * math.cos(a), at[1] + out * math.sin(a))
        sheet.stroke([at, end], pen * 0.5, pen * 0.4, 0.8)
        sheet.dot(end, r * 0.055, 0.95)
    sheet.shape(arc(at, r * 0.16, 0, TAU, 16)[:-1], 0.1, 0.9, pen, gold)


def leaf(sheet, root, angle, long, bend=0.35, wash=0.62, pen=None, side=1):
    """A leaf that curls over to one side, dark, with a light rib."""
    pen = pen or long * 0.02
    spine = curve([(0, 0), (long * 0.35, side * long * bend * 0.20), (long * 0.72, side * long * bend * 0.62), (long, side * long * bend * 1.35)], 8)
    way = np.gradient(spine, axis=0)
    way /= np.hypot(way[:, 0], way[:, 1])[:, None]
    across = np.stack([-way[:, 1], way[:, 0]], 1)
    t = np.linspace(0, 1, len(spine))[:, None]
    wide = long * 0.19 * np.sin(np.pi * t ** 0.80) ** 0.9
    teeth = 1 + 0.10 * np.abs(np.sin(t * math.pi * 4))
    shape = np.concatenate([spine + across * wide * teeth, (spine - across * wide * teeth * 0.85)[::-1]])
    sheet.shape(turned(shape, angle, root), wash, 0.95, pen)
    sheet.stroke(turned(spine[2:-4], angle, root), pen * 1.8, pen * 0.8, wash * 0.25, 'wash')


def tendril(sheet, at, r, start, way=1, pen=2.0, turns=1.35, ink=0.9):
    sheet.stroke(spiral(at, r, start, turns, way), pen, pen * 0.6, ink)
    sheet.dot(spiral(at, r, start, turns, way)[-1], pen * 0.95, ink)


def cloud(sheet, at, r, turn=0.0, wash=0.24, pen=None, flip=False, tail=True, gold=0.0):
    """A cloud as a wish-granting sceptre ends: three curls, and what it trails."""
    pen = pen or r * 0.055
    if tail:
        for k, (long, low) in enumerate(((2.7, 0.52), (2.0, 0.86))):
            path = curve([(-0.2, low * 0.6), (-0.9, low), (-1.6, low * 0.55), (-long, low * 0.95)], 12)
            body = turned(path, turn, at, r, flip)
            sheet.stroke(body, r * 0.34, r * 0.03, wash, 'wash')
            sheet.stroke(turned(path + (0, 0.15), turn, at, r, flip), pen, pen * 0.4, 0.9)
            sheet.stroke(turned(path - (0, 0.15), turn, at, r, flip), pen, pen * 0.4, 0.9)
    lobes = (((-0.62, 0.30), 0.62, 1), ((0.66, 0.26), 0.60, -1), ((0.0, -0.32), 0.74, 1))
    for middle, size, way in lobes:
        c = turned([middle], turn, at, r, flip)[0]
        sheet.shape(arc(c, r * size, 0, TAU, 40)[:-1], wash, 0.92, pen, gold)
    # the lobes are one cloud: the lines between them go
    inside = turned(curve([(-0.75, 0.25), (-0.1, -0.35), (0.75, 0.22), (0.1, 0.55)], 10, True), turn, at, r, flip)
    for layer in ('line', 'gold'):
        sheet.fill(inside, 0, layer)
    sheet.fill(inside, wash)
    for middle, size, way in lobes:
        c = turned([middle], turn, at, r, flip)[0]
        line = spiral((0, 0), size * 0.72, math.pi * (0.5 if middle[1] > 0 else 0.35), 1.45, way)
        sheet.stroke(turned(line, turn, c, r, flip), pen, pen * 0.7, 0.92)


def scallop(sheet, at, r, rings, wash, pen, foam=True, gold=0.0):
    """One wave of many that lie over each other like scales."""
    sheet.shape(arc(at, r, 0, TAU, 48)[:-1], wash, 0.92, pen)
    for k in range(1, rings):
        sheet.stroke(arc(at, r * (1 - k / rings * 0.9), math.pi, TAU, 36), pen * (0.9 if k % 2 else 0.6), None, 0.85 if k % 2 else 0.6)
    if gold:
        sheet.shape(arc(at, r * 0.20, math.pi, TAU, 20), 0, 0.9, pen * 0.8, gold)


# ---- borders: along a sheet from y0 to y1, `count` of them round it

def fret(sheet, y0, y1, count, pen, ink=0.92):
    """The key fret."""
    wide, high = sheet.w / count, y1 - y0
    path = [(0, 1), (0, 0), (0.80, 0), (0.80, 0.76), (0.28, 0.76), (0.28, 0.36), (0.52, 0.36), (0.52, 0.52)]
    for i in range(count):
        points = np.array([((i + 0.08 + 0.84 * x) * wide, y0 + (0.10 + 0.80 * y) * high) for x, y in path])
        line = np.concatenate([np.linspace(a, b, 6) for a, b in zip(points, points[1:])])
        sheet.stroke(line, pen, pen, ink)
        sheet.stroke([points[0], points[0] + (0.24 * wide * 0.84, 0)], pen, pen, ink)


def panels(sheet, y0, y1, count, pen, up=True, wash=0.20, gold=0.6):
    """Lotus panels, side by side, open to the foot or to the neck."""
    wide, high = sheet.w / count, y1 - y0
    for i in range(count):
        def at(points):
            return [((i + 0.5 + x) * wide, y1 - y * high if up else y0 + y * high) for x, y in points]
        outer = [(-0.46, 0.0), (-0.47, 0.52), (-0.40, 0.78), (-0.20, 0.90), (0, 1.0), (0.20, 0.90), (0.40, 0.78), (0.47, 0.52), (0.46, 0.0)]
        sheet.shape(at(curve(outer, 6)), wash, 0.95, pen * 1.5)
        inner = [(x * 0.72, 0.02 + y * 0.80) for x, y in outer]
        sheet.shape(at(curve(inner, 6)), 0.0, 0.8, pen * 0.7)
        for s in (1, -1):
            sheet.stroke(at(spiral((s * 0.13, 0.36), 0.15, math.pi * (0.5 if s > 0 else 0.5), 1.2, s) * (1, 1)), pen, pen * 0.6, 0.9)
        middle = at([(0, 0.60)])[0]
        sheet.shape(arc(middle, wide * 0.08, 0, TAU, 14)[:-1], 0.35, 0.9, pen * 0.8, gold)


def leaves(sheet, y0, y1, count, pen, up=True, wash=0.55):
    """Plantain leaves, tall and pointed."""
    wide, high = sheet.w / count, y1 - y0
    for layer in (0, 1):
        for i in range(count):
            x = (i + 0.5 * (1 - layer)) * wide
            tall = high * (1.0 if layer else 0.72)
            side = [(0.46 * math.sin(math.pi * min(1, 0.36 + 0.64 * t)) ** 0.8, t) for t in np.linspace(0, 1, 16)]
            shape = [(x + s * wide, t) for s, t in side] + [(x - s * wide, t) for s, t in reversed(side)]
            shape = [(a, y1 - t * tall if up else y0 + t * tall) for a, t in shape]
            sheet.shape(shape, wash if layer else wash * 0.6, 0.95, pen)
            if layer:
                for s in (1, -1):
                    rib = [(x + s * w * wide * 0.55, y1 - t * tall if up else y0 + t * tall) for w, t in side[1:-3]]
                    sheet.stroke(rib, pen * 1.4, pen * 0.7, wash * 0.2, 'wash')
                sheet.stroke([(x, y1 if up else y0), (x, y1 - 0.86 * tall if up else y0 + 0.86 * tall)], pen * 2.0, pen * 0.8, wash * 0.1, 'wash')


def bands(sheet, y, *lines):
    """Lines all the way round: (how far below y, how broad, ink)."""
    for off, wide, ink in lines:
        sheet.fill([(-2, y + off - wide / 2), (sheet.w + 2, y + off - wide / 2), (sheet.w + 2, y + off + wide / 2), (-2, y + off + wide / 2)], ink, 'line')


def gilt(sheet, y, wide):
    sheet.fill([(-2, y - wide / 2), (sheet.w + 2, y - wide / 2), (sheet.w + 2, y + wide / 2), (-2, y + wide / 2)], 1.0, 'gold')


def scroll(sheet, y0, y1, count, pen, flower='lotus', wash=0.30, phase=0.0):
    """Flowers on a vine that winds up and down round the body, with curls and leaves in every bend."""
    middle, high = (y0 + y1) / 2, y1 - y0
    step = sheet.w / count
    xs = np.linspace(-0.5 * step, sheet.w + 0.5 * step, 60 * (count + 1))
    ys = middle + 0.30 * high * np.cos(math.pi * (xs / step + phase))
    vine = np.stack([xs, ys], 1)
    sheet.stroke(vine, pen * 1.7, pen * 1.7, 0.9)
    for i in range(count):
        s = 1 if i % 2 == 0 else -1
        x = (i + 0.0) * step - phase * step
        # the flower sits in the bend, the curls beside it
        for side in (1, -1):
            c = (x + side * 0.40 * step, middle - s * 0.24 * high)
            tendril(sheet, c, 0.15 * high, math.pi * (0.5 if s > 0 else -0.5), side * s, pen * 1.2)
            leaf(sheet, (x + side * 0.27 * step, middle + s * 0.10 * high), math.pi / 2 * -s + side * s * 0.9, 0.30 * high, 0.5, 0.62, pen * 0.8, side * s)
            leaf(sheet, (x + side * 0.55 * step, middle + s * 0.02 * high), math.pi / 2 * -s - side * s * 0.35, 0.24 * high, 0.5, 0.62, pen * 0.8, -side * s)
        at = (x, middle - s * 0.10 * high)
        if flower == 'lotus':
            lotus(sheet, (at[0], at[1] + s * 0.14 * high), 0.31 * high, -math.pi / 2 * s, wash, pen)
        else:
            peony(sheet, at, 0.33 * high, 0.3 * i, wash, pen)
