"""python copies.py <drawings folder> <assets folder>: the pictures nobody draws here.

Two posters are the band's own; the carpet, the wallpaper and the screens are read by the game as they were drawn; the ceiling is one colour.
The order of the whole: portraits, prints, posters, screens, drawn; this; then toys.py and build.py in Blender; font.py, gui.py and fx.py; and at
last the scenario es_examples_claw_assets, which makes the prefabs of it."""
import os
import shutil
import sys

from PIL import Image

drawings, assets = (os.path.abspath(a) for a in sys.argv[1:3])
band = os.path.join(assets, '..', 'es_examples_band', 'textures', 'gui')
for name, song in (('poster_swamp', 'swamp_shuffle'), ('poster_disco', 'crypt_disco')):
    shutil.copy(f'{band}/{song}.png', f'{drawings}/{name}.png')
room = f'{assets}/textures/room'
os.makedirs(room, exist_ok=True)
for name in ('carpet', 'wallpaper', 'screens'):
    shutil.copy(f'{drawings}/{name}.png', f'{room}/{name}.png')
Image.new('RGBA', (4, 4), (39, 36, 63, 255)).save(f'{room}/ceiling.png')
print('copied')
