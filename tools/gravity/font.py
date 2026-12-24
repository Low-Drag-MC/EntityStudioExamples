"""python font.py <fonts folder> <assets folder>: the stencil the interface is written in. Needs fontTools.

Of the Chinese one only the signs the texts have are kept: run it again when a text gets a new one.
"""
import json
import shutil
import sys

from fontTools import subset

FONTS, ASSETS = sys.argv[1:3]
OUT = ASSETS + '/font'
texts = json.load(open(ASSETS + '/lang/zh_cn.json', encoding='utf8'))
signs = {c for k, v in texts.items() if any(kind in k for kind in ('.hud.', '.slip.', '.gun.')) for c in v if ord(c) > 0x2000}
options = subset.Options(layout_features=[], name_IDs=[0, 1, 2, 13, 14], notdef_outline=True)
font = subset.load_font(f'{FONTS}/ZCOOLQingKeHuangYou-Regular.ttf', options)
one = subset.Subsetter(options)
one.populate(unicodes=[ord(c) for c in signs])
one.subset(font)
subset.save_font(font, f'{OUT}/label.ttf', options)
missing = signs - {chr(c) for c in font.getBestCmap()}
print(len(signs), 'signs, missing', ''.join(sorted(missing)) or 'none')
shutil.copy(f'{FONTS}/SairaStencilOne-Regular.ttf', f'{OUT}/stencil.ttf')
shutil.copy(f'{FONTS}/sairastencilone_OFL.txt', f'{OUT}/stencil_license.txt')
shutil.copy(f'{FONTS}/zcoolqingkehuangyou_OFL.txt', f'{OUT}/label_license.txt')
providers = [{'type': 'ttf', 'file': f'es_examples_gravity:{name}.ttf', 'shift': [0, 0], 'size': 9.0, 'oversample': 16, 'skip': ''} for name in ('stencil', 'label')]
json.dump({'providers': providers + [{'type': 'reference', 'id': 'minecraft:default'}]}, open(f'{OUT}/sign.json', 'w', newline='\n'), indent=2)
