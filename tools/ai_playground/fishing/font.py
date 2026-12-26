"""python font.py <fonts folder> <assets folder>: what the interface is written with. Needs fontTools.

IM Fell English for what is printed, Caveat for what the keeper wrote, LXGW WenKai for Chinese, all under the SIL Open Font License. Of the
Chinese signs only those the texts have are kept: run it again when a text gets a new one.
"""
import json
import os
import shutil
import sys

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

FONTS, ASSETS = sys.argv[1:3]
sys.stdout.reconfigure(encoding='utf-8')
OUT = ASSETS + '/font'
os.makedirs(OUT, exist_ok=True)
texts = json.load(open(ASSETS + '/lang/zh_cn.json', encoding='utf8'))
signs = {ord(c) for k, v in texts.items() if 'subtitle' not in k for c in v if ord(c) > 0x2000}
# the names of keys come from the game
signs |= {ord(c) for c in '左右中键鼠标按钮侧空格向上下箭头回车退换档大写锁定控制'}
latin = set(range(0x20, 0x180)) | {0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x2026}


def cut(path, wanted, name, terms, called=None, **axes):
    font = TTFont(f'{FONTS}/{path}')
    if axes:
        font = instancer.instantiateVariableFont(font, axes)
    options = subset.Options(layout_features=['kern'], name_IDs=[0, 1, 2, 13, 14], notdef_outline=True)
    one = subset.Subsetter(options)
    one.populate(unicodes=wanted)
    one.subset(font)
    if called:
        # its makers keep its name for the whole font
        for record in font['name'].names:
            if record.nameID == 1:
                record.string = called
    subset.save_font(font, f'{OUT}/{name}.ttf', options)
    shutil.copy(f'{FONTS}/{terms}', f'{OUT}/{name}_license.txt')
    print(name, len(wanted), 'signs, missing', ''.join(chr(c) for c in sorted(wanted - set(font.getBestCmap())) if c > 0x2000) or 'none')


def write(name, *files):
    providers = [{'type': 'ttf', 'file': f'es_examples_fishing:{file}.ttf', 'shift': shift, 'size': size, 'oversample': 16, 'skip': ''} for file, size, shift in files]
    json.dump({'providers': providers + [{'type': 'reference', 'id': 'minecraft:default'}]}, open(f'{OUT}/{name}.json', 'w', newline='\n'), indent=2)


cut('ofl_imfellenglish_IMFeENrm28P.ttf', latin, 'fell', 'ofl_imfellenglish_OFL.txt')
cut('ofl_imfellenglish_IMFeENit28P.ttf', latin, 'fell_italic', 'ofl_imfellenglish_OFL.txt')
cut('ofl_caveat_Caveat_5Bwght_5D.ttf', latin, 'caveat', 'ofl_caveat_OFL.txt', wght=600)
cut('LXGWWenKai-Medium.ttf', signs, 'kai', 'wenkai_OFL.txt', 'Bottle Kai')
write('book', ('fell', 9.5, [0, 0]), ('kai', 9.0, [0, 0]))
write('slant', ('fell_italic', 9.5, [0, 0]), ('kai', 9.0, [0, 0]))
write('hand', ('caveat', 10.5, [0, 0]), ('kai', 8.6, [0, 0]))
