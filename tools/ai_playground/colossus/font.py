"""python font.py <fonts folder> <assets folder>: what the interface is written with. Needs fontTools.

Alegreya for Latin, Ma Shan Zheng for Chinese, both under the SIL Open Font License. Of the Chinese one only the signs the
texts have are kept: run it again when a text gets a new one.
"""
import json
import os
import shutil
import sys

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

FONTS, ASSETS = sys.argv[1:3]
OUT = ASSETS + '/font'
os.makedirs(OUT, exist_ok=True)
texts = json.load(open(ASSETS + '/lang/zh_cn.json', encoding='utf8'))
signs = {ord(c) for k, v in texts.items() if '.ui.' in k for c in v if ord(c) > 0x2000}
# and the names of keys and buttons
signs |= {ord(c) for c in '鼠标左右中键空格潜行按'}
latin = set(range(0x20, 0x180)) | {0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x2026}


def cut(font, wanted, name):
    options = subset.Options(layout_features=['kern'], name_IDs=[0, 1, 2, 13, 14], notdef_outline=True)
    one = subset.Subsetter(options)
    one.populate(unicodes=wanted)
    one.subset(font)
    subset.save_font(font, f'{OUT}/{name}.ttf', options)
    print(name, len(wanted), 'signs, missing', ''.join(chr(c) for c in sorted(wanted - set(font.getBestCmap())) if c > 0x2000) or 'none')


cut(instancer.instantiateVariableFont(TTFont(f'{FONTS}/alegreya/Alegreya.ttf'), {'wght': 700}), latin, 'latin')
cut(TTFont(f'{FONTS}/MaShanZheng-Regular.ttf'), signs, 'brush')
shutil.copy(f'{FONTS}/alegreya/OFL.txt', f'{OUT}/latin_license.txt')
shutil.copy(f'{FONTS}/OFL.txt', f'{OUT}/brush_license.txt')
providers = [{'type': 'ttf', 'file': f'es_examples_colossus:{name}.ttf', 'shift': [0, 0], 'size': size, 'oversample': 16, 'skip': ''}
             for name, size in (('latin', 10.0), ('brush', 10.5))]
json.dump({'providers': providers + [{'type': 'reference', 'id': 'minecraft:default'}]},
          open(f'{OUT}/brush.json', 'w', newline='\n'), indent=2)
