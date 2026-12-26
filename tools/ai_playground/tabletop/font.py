"""python font.py <fonts folder> <assets folder>: what the interface is written with. Needs fontTools.

Grandstander for Latin, ZCOOL KuaiLe for Chinese, both under the SIL Open Font License. Of the Chinese one only the signs the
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
signs = {ord(c) for k, v in texts.items() if 'subtitle' not in k for c in v if ord(c) > 0x2000}
latin = set(range(0x20, 0x180)) | {0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x2026}


def cut(font, wanted, name):
    options = subset.Options(layout_features=['kern'], name_IDs=[0, 1, 2, 13, 14], notdef_outline=True)
    one = subset.Subsetter(options)
    one.populate(unicodes=wanted)
    one.subset(font)
    subset.save_font(font, f'{OUT}/{name}.ttf', options)
    print(name, len(wanted), 'signs, missing', ''.join(chr(c) for c in sorted(wanted - set(font.getBestCmap())) if c > 0x2000) or 'none')


cut(instancer.instantiateVariableFont(TTFont(f'{FONTS}/grandstander/Grandstander.ttf'), {'wght': 700}), latin, 'latin')
cut(TTFont(f'{FONTS}/kuaile/ZCOOLKuaiLe-Regular.ttf'), signs, 'kuaile')
shutil.copy(f'{FONTS}/grandstander/OFL.txt', f'{OUT}/latin_license.txt')
shutil.copy(f'{FONTS}/kuaile/OFL.txt', f'{OUT}/kuaile_license.txt')
providers = [{'type': 'ttf', 'file': f'es_examples_tabletop:{name}.ttf', 'shift': shift, 'size': size, 'oversample': 16, 'skip': ''}
             for name, size, shift in (('latin', 9.0, [0, 0]), ('kuaile', 9.5, [0, 0]))]
json.dump({'providers': providers + [{'type': 'reference', 'id': 'minecraft:default'}]},
          open(f'{OUT}/toys.json', 'w', newline='\n'), indent=2)
