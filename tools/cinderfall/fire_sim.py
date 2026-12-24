"""Burns the fires the arena's effects are drawn with: gas simulated in a box of cells, looked at from the front, one
cell to a pixel. Run by build_fire.py."""
import numba
import numpy
import scipy.fft

THREADS = 4
numba.set_num_threads(min(THREADS, numba.config.NUMBA_DEFAULT_NUM_THREADS))


@numba.njit(fastmath=True, inline='always')
def _along(x, n, round):
    """The cell `x` is in, the one after it, and how far on the way it is."""
    if round:
        x -= numpy.floor(x / n) * n
        a = min(int(x), n - 1)
        return a, (a + 1) % n, x - a
    x = min(max(x, 0.0), n - 1.001)
    a = int(x)
    return a, a + 1, x - a


@numba.njit(parallel=True, fastmath=True, cache=True)
def _carry(q, u, v, w, dt, round):
    nx, ny, nz = q.shape
    out = numpy.empty_like(q)
    for i in numba.prange(nx):
        for j in range(ny):
            for k in range(nz):
                a, d, fx = _along(i - dt * u[i, j, k], nx, round)
                b, e, fy = _along(j - dt * v[i, j, k], ny, False)
                c, f, fz = _along(k - dt * w[i, j, k], nz, False)
                out[i, j, k] = (
                    (1 - fx) * ((1 - fy) * ((1 - fz) * q[a, b, c] + fz * q[a, b, f])
                                + fy * ((1 - fz) * q[a, e, c] + fz * q[a, e, f]))
                    + fx * ((1 - fy) * ((1 - fz) * q[d, b, c] + fz * q[d, b, f])
                            + fy * ((1 - fz) * q[d, e, c] + fz * q[d, e, f])))
    return out


@numba.njit(parallel=True, fastmath=True, cache=True)
def _sharpen(q, there, back, u, v, w, dt, round):
    """MacCormack: what carrying it there and back lost is given back, within what stood round where it came from."""
    nx, ny, nz = q.shape
    out = numpy.empty_like(q)
    for i in numba.prange(nx):
        for j in range(ny):
            for k in range(nz):
                a, d, _ = _along(i - dt * u[i, j, k], nx, round)
                b, e, _ = _along(j - dt * v[i, j, k], ny, False)
                c, f, _ = _along(k - dt * w[i, j, k], nz, False)
                least = most = q[a, b, c]
                for x in (a, d):
                    for y in (b, e):
                        for z in (c, f):
                            least = min(least, q[x, y, z])
                            most = max(most, q[x, y, z])
                value = there[i, j, k] + 0.5 * (q[i, j, k] - back[i, j, k])
                out[i, j, k] = min(max(value, least), most)
    return out


class Gas:
    """A box of gas, `size` cells across, up and deep; velocities in cells a second. What leaves a `round` one on one
    side comes in at the other."""

    def __init__(self, size, seed=1, round=False):
        self.size = size
        self.round = round
        self.random = numpy.random.default_rng(seed)
        self.u, self.v, self.w = (numpy.zeros(size, numpy.float32) for _ in range(3))
        # how much of it is still to burn, 1 as it comes; smoke it has left
        self.fuel = numpy.zeros(size, numpy.float32)
        self.smoke = numpy.zeros(size, numpy.float32)
        self.x, self.y, self.z = numpy.meshgrid(*(numpy.arange(n, dtype=numpy.float32) for n in size), indexing='ij')
        kx, ky = (scipy.fft.fftfreq(n).astype(numpy.float32) * 2 * numpy.pi for n in size[:2])
        kz = scipy.fft.rfftfreq(size[2]).astype(numpy.float32) * 2 * numpy.pi
        self.k = (kx[:, None, None], ky[None, :, None], kz[None, None, :])
        self.k2 = self.k[0] ** 2 + self.k[1] ** 2 + self.k[2] ** 2
        self.k2[0, 0, 0] = 1
        edge = numpy.minimum(self.z, size[2] - 1 - self.z)
        if not round:
            edge = numpy.minimum(edge, numpy.minimum(self.x, size[0] - 1 - self.x))
        up = size[1] - 1 - self.y
        # nothing comes back in at the far side
        self.open = numpy.clip(numpy.minimum(edge, up) / 6, 0, 1).astype(numpy.float32)
        self.time = 0.0

    def carry(self, q, dt):
        there = _carry(q, self.u, self.v, self.w, dt, self.round)
        back = _carry(there, self.u, self.v, self.w, -dt, self.round)
        return _sharpen(q, there, back, self.u, self.v, self.w, dt, self.round)

    def step(self, dt, burns, lift, curl, swells=0.0, drag=0.6, smokes=0.5, thins=0.9):
        """`burns`: of its fuel a second. `lift`: what heat pulls up by. `curl`: how much of the eddies the cells blur
        away is put back. `swells`: how much it grows as it burns."""
        fuel, smoke = self.carry(self.fuel, dt), self.carry(self.smoke, dt)
        u, v, w = self.carry(self.u, dt), self.carry(self.v, dt), self.carry(self.w, dt)
        lit = fuel > 0.02
        fuel = numpy.maximum(fuel - burns * dt, 0)
        heat = self.heat(fuel)
        smoke = (smoke + lit * smokes * dt * (1 - fuel)) * (1 - thins * dt)
        v += lift * dt * (heat + 0.12 * smoke)
        if curl:
            ox = self.rate(w, 1) - self.rate(v, 2)
            oy = self.rate(u, 2) - self.rate(w, 0)
            oz = self.rate(v, 0) - self.rate(u, 1)
            size = numpy.sqrt(ox * ox + oy * oy + oz * oz)
            nx, ny, nz = (self.rate(size, axis) for axis in range(3))
            length = numpy.sqrt(nx * nx + ny * ny + nz * nz) + 1e-3
            nx, ny, nz = nx / length, ny / length, nz / length
            u += curl * dt * (ny * oz - nz * oy)
            v += curl * dt * (nz * ox - nx * oz)
            w += curl * dt * (nx * oy - ny * ox)
        still = (1 - drag * dt) * self.open
        u, v, w = u * still, v * still, w * still
        self.u, self.v, self.w = self.even(u, v, w, swells * lit * numpy.clip(heat, 0, 1) if swells else None)
        self.fuel, self.smoke = fuel * self.open, smoke * self.open
        self.time += dt

    def rate(self, q, axis):
        """How much it changes from one cell to the next."""
        if self.round and axis == 0:
            return (numpy.roll(q, -1, 0) - numpy.roll(q, 1, 0)) / 2
        return numpy.gradient(q, axis=axis)

    def even(self, u, v, w, grows):
        """As much flows out of a cell as into it, and more by `grows` where it swells."""
        a, b, c = (scipy.fft.rfftn(q, workers=THREADS) for q in (u, v, w))
        kx, ky, kz = self.k
        over = kx * a + ky * b + kz * c
        if grows is not None:
            over = over + 1j * scipy.fft.rfftn((grows - grows.mean()).astype(numpy.float32), workers=THREADS)
        over = over / self.k2
        return tuple(scipy.fft.irfftn(q - k * over, s=self.size, workers=THREADS).astype(numpy.float32)
                     for q, k in ((a, kx), (b, ky), (c, kz)))

    @staticmethod
    def heat(fuel):
        """Hottest soon after it catches, cooling as it burns out."""
        return numpy.clip(fuel * 1.45, 0, 1) ** 1.2

    def seen(self, thick=0.16, soot=0.05, above=0.0):
        """From the front, and from so far `above` that what is a cell further off is so many higher up: how hot what is
        seen is, how much it hides of what is behind it, and how much of that is smoke, each times how much it hides."""
        fire = thick * numpy.clip((self.fuel - 0.1) / 0.18, 0, 1)
        smoke = soot * self.smoke
        heat = self.heat(self.fuel)
        nx, ny, nz = self.size
        rows = ny + int(numpy.ceil(above * nz))
        left = numpy.ones((nx, rows), numpy.float32)
        hot, gone = numpy.zeros_like(left), numpy.zeros_like(left)
        for k in range(nz):
            up = int(above * k)
            part = above * k - up
            there = [numpy.zeros((nx, rows + 1), numpy.float32) for _ in range(3)]
            for q, to in zip((fire[:, :, k], smoke[:, :, k], fire[:, :, k] * heat[:, :, k]), there):
                to[:, up:up + ny] += (1 - part) * q
                to[:, up + 1:up + 1 + ny] += part * q[:, :rows - up]
            burns, smokes, light = (q[:, :rows] for q in there)
            dense = burns + smokes
            shows = left * (1 - numpy.exp(-dense)) / numpy.maximum(dense, 1e-6)
            hot += shows * light
            gone += shows * smokes
            left = left * numpy.exp(-dense)
        # the picture's rows go down
        return numpy.stack([hot, 1 - left, gone], axis=-1).transpose(1, 0, 2)[::-1]


def waves(random, count, long, fast=(1.5, 6), round=0):
    """A smooth noise of place and time, the same whichever way one looks, its waves about `long` cells; the same again
    after `round` cells across, if any."""
    ways = random.normal(size=(count, 3))
    ways *= (2 * numpy.pi / (long * random.uniform(0.7, 1.8, count)) / numpy.linalg.norm(ways, axis=1))[:, None]
    if round:
        ways[:, 0] = numpy.rint(ways[:, 0] * round / (2 * numpy.pi)) * 2 * numpy.pi / round
    late, turns = random.uniform(0, 2 * numpy.pi, count), random.uniform(*fast, count)
    return lambda x, y, z, t=0.0: sum(numpy.sin(a[0] * x + a[1] * y + a[2] * z + f * t + p)
                                      for a, f, p in zip(ways, turns, late)) * (2 / count) ** 0.5
