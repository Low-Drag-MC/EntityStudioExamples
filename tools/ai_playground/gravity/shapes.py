"""python tools/ai_playground/gravity/shapes.py: the ball what glows is made of, and the rod of cords and threads."""
import math
import pathlib

OUT = pathlib.Path(__file__).resolve().parents[3] / 'src/main/resources_ai_playground/assets/es_examples_gravity/es/sources'


def write(name, rows):
    """rows of (place, uv, normal), each row as long as the next; seen from where a row runs to the right and the next is under it."""
    lines, across = ['mtllib shine.mtl', f'o {name}', 'usemtl shine'], len(rows[0])
    first = len(lines)
    for row in rows:
        for p, uv, n in row:
            lines += ['v %.5f %.5f %.5f' % p, 'vt %.5f %.5f' % uv, 'vn %.5f %.5f %.5f' % n]
    at = lambda i, j: i * across + j + 1
    for i in range(len(rows) - 1):
        for j in range(across - 1):
            a, b, c, d = at(i, j), at(i + 1, j), at(i + 1, j + 1), at(i, j + 1)
            for tri in ((a, b, c), (a, c, d)):
                if len({lines[first + 3 * (k - 1)] for k in tri}) == 3:
                    lines.append('f ' + ' '.join('%d/%d/%d' % (k, k, k) for k in tri))
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / (name + '.obj')).write_text('\n'.join(lines) + '\n', newline='\n')


def ball(around=36, rings=20):
    """One block across, about the origin."""
    rows = []
    for i in range(rings + 1):
        a = math.pi * i / rings
        row = []
        for j in range(around + 1):
            b = 2 * math.pi * j / around
            n = (math.sin(a) * math.cos(b), math.cos(a), -math.sin(a) * math.sin(b))
            n = tuple(0.0 if abs(v) < 1e-9 else v for v in n)
            row.append((tuple(v / 2 for v in n), (j / around, i / rings), n))
        rows.append(row)
    write('ball', rows)


def rod(around=10):
    """One block thick and one long, from the origin along -z."""
    rows = []
    for z in (0.0, -1.0):
        row = []
        for j in range(around + 1):
            b = 2 * math.pi * (j % around) / around
            n = (math.cos(b), math.sin(b), 0.0)
            row.append(((n[0] / 2, n[1] / 2, z), (j / around, -z), n))
        rows.append(row)
    write('rod', rows)


ball()
rod()
(OUT / 'shine.mtl').write_text('newmtl shine\nKd 1 1 1\n', newline='\n')
