"""Keys whole poses into clips: whatever a pose leaves out is as the piece stands."""
from kit import Clip


class Actor:
    def __init__(self, body, stand):
        self.stand, self.keys = stand, list(stand)

    def pose(self, *under, **over):
        """The standing pose with those of `under` over it, one over another, and `over` over them all."""
        out = {k: self.stand[k] for k in self.keys}
        for layer in under:
            out.update(layer)
        out.update(over)
        return out

    def clip(self, name, seconds, *keys):
        """keys: (time, pose, ...) with a pose a dict of controls or a tuple of dicts."""
        clip = Clip(name, seconds)
        for t, *poses in keys:
            clip.key(t, **self.pose(*poses))
        return clip


def moved(layer_y):
    """Trails what hangs: the gown's four sides bent back by degrees, the lower half more."""
    from gaits import add

    def layer(t, c):
        for way in 'FBLR':
            k = {'F': 0.55, 'B': 1.0}.get(way, 0.8)
            add(c, f'gown{way}1_r', (layer_y * k, 0, 0))
            add(c, f'gown{way}2_r', (layer_y * 0.9 * k, 0, 0))
        if 'stole1_r' in c:
            add(c, 'stole1_r', (layer_y * 0.55, 0, 0))
            add(c, 'stole2_r', (layer_y * 0.5, 0, 0))
    return layer
