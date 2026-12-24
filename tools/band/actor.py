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
