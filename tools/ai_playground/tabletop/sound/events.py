"""Every sound event of The Nursery Floor War: who makes it, how loud it is, how far it is heard, what the subtitle says."""
import json
import os

import numpy as np

import sound as s

SPACE = 'es_examples_tabletop'
SOUNDS = os.path.join(s.ROOT, 'src', 'main', 'resources_ai_playground', 'assets', SPACE, 'sounds')
TABLE = os.path.join(os.path.dirname(SOUNDS), 'sounds.json')
WORDS = os.path.join(s.WORK, 'subtitles.json')

NEAR, FAR, EAR = 24, 48, None

# name: (module.function, how many variants, loudness, heard over so many blocks or None at the ear, English, Chinese)
# The loudness is that of the loudest 0.4 s for what ends, and of the whole for loops, in LUFS. What is heard most is softest:
# fifty who fight come to about the loudness of the music of war.
EVENTS = {
    'hit_toy': ('fight.hit_toy', 5, -30, NEAR, 'Tin clinks', '铁皮叮当'),
    'hit_mouse': ('fight.hit_mouse', 5, -30.5, NEAR, 'Mouse is hit', '老鼠被击中'),
    'hit_building': ('fight.hit_building', 4, -30.5, NEAR, 'Blocks are struck', '积木被敲击'),
    'musket': ('fight.musket', 4, -28.5, NEAR, 'Cork gun pops', '软木枪噗响'),
    'sling': ('fight.sling', 3, -31.5, NEAR, 'Sling whirls', '投石索飞旋'),
    'tower': ('fight.tower', 3, -30, NEAR, 'Rubber band snaps', '橡皮筋弹射'),
    'cannon': ('fight.cannon', 3, -24, FAR, 'Toy cannon fires', '玩具大炮开火'),
    'burst': ('fight.burst', 3, -25, FAR, 'Cannonball lands', '炮弹落地'),
    'fall_toy': ('fight.fall_toy', 4, -29, NEAR, 'Toy topples over', '玩具倒下'),
    'fall_mouse': ('fight.fall_mouse', 4, -29.5, NEAR, 'Mouse flops down', '老鼠倒下'),
    'gather': ('work.gather', 5, -34, NEAR, 'Something is picked up', '拾取物资'),
    'bring': ('work.bring', 3, -31.5, NEAR, 'Goods are stored', '物资入库'),
    'hammer': ('work.hammer', 4, -33.5, NEAR, 'Tiny hammer taps', '小锤敲打'),
    'laid': ('work.laid', 2, -30, NEAR, 'Building is begun', '开始搭建'),
    'built': ('work.built', 2, -26.5, NEAR, 'Building is finished', '搭建完成'),
    'crumble': ('work.crumble', 3, -23.5, FAR, 'Blocks tumble down', '积木倒塌'),
    'burns': ('work.burns', 4, -34.5, NEAR, 'Small fire crackles', '小火噼啪'),
    'trained': ('work.trained', 3, -28, NEAR, 'New recruit is wound up', '新兵上好发条'),
    'camp': ('work.camp', 1, -24.5, NEAR, 'Flag is raised', '旗帜升起'),
    'hero_toys': ('calls.hero_toys', 1, -18, EAR, 'The Nutcracker steps forth', '胡桃夹子登场'),
    'hero_mice': ('calls.hero_mice', 1, -18.5, EAR, 'The Mouse King steps forth', '鼠王登场'),
    'select': ('calls.select', 2, -31, EAR, None, None),
    'order': ('calls.order', 2, -29, EAR, None, None),
    'refused': ('calls.refused', 1, -26, EAR, 'That cannot be done', '无法执行'),
    'alarm': ('calls.alarm', 1, -18.5, EAR, 'We are under attack', '遭到攻击'),
    'begin': ('calls.begin', 1, -17.5, EAR, 'To battle', '开战'),
    'won': ('calls.won', 1, -17.5, EAR, 'The band plays for the victor', '乐队高奏凯歌'),
    'lost': ('calls.lost', 1, -20, EAR, 'Music box runs down', '八音盒缓缓停转'),
}
# unit: (loudness, English when chosen, Chinese, English when sent off, Chinese)
UNITS = {
    'robot': (-23, 'Robot beeps', '机器人哔哔应答', 'Robot sets off', '机器人出发'),
    'soldier': (-23, 'Tin soldier reports', '锡兵报到', 'Tin soldier sets off', '锡兵出发'),
    'musketeer': (-23, 'Musketeer reports', '火枪手报到', 'Musketeer sets off', '火枪手出发'),
    'cannon': (-23, 'Cannon creaks', '大炮吱嘎作响', 'Cannon rolls off', '大炮出发'),
    'nutcracker': (-22.5, 'Nutcracker clacks', '胡桃夹子咔哒应答', 'Nutcracker sets off', '胡桃夹子出发'),
    'gatherer': (-24, 'Gatherer asks', '采集鼠发问', 'Gatherer scurries off', '采集鼠出发'),
    'swordmouse': (-24, 'Sword mouse reports', '剑鼠报到', 'Sword mouse sets off', '剑鼠出发'),
    'slinger': (-24, 'Slinger giggles', '投石鼠窃笑', 'Slinger sets off', '投石鼠出发'),
    'ram': (-23.5, 'Ram crew reports', '攻城鼠报到', 'Ram rolls off', '攻城车出发'),
    'mouse_king': (-22.5, 'The Mouse King deigns to answer', '鼠王应声', 'The Mouse King sets off', '鼠王出发'),
}
for _name, (_loud, *_words) in UNITS.items():
    EVENTS[f'reply_{_name}'] = (f'replies.{_name}', 3, _loud, NEAR, *_words[:2])
for _name, (_loud, *_words) in UNITS.items():
    EVENTS[f'go_{_name}'] = (f'replies.{_name}', 3, _loud, NEAR, *_words[2:])
EVENTS |= {
    'march_toys_loop': ('place.march_toys_loop', 1, -31, NEAR, 'Tin feet march', '铁皮脚步齐响'),
    'march_mice_loop': ('place.march_mice_loop', 1, -32, NEAR, 'Tiny paws patter', '小爪子窸窣作响'),
    'night_loop': ('place.night_loop', 1, -40, EAR, None, None),
    'cat_purr_loop': ('place.cat_purr_loop', 1, -33, NEAR, 'Cat purrs', '猫打呼噜'),
    'cat_stirs': ('place.cat_stirs', 2, -29, NEAR, 'Cat stirs in its sleep', '猫在梦中翻身'),
    'train_loop': ('place.train_loop', 1, -34, NEAR, 'Toy train clatters', '玩具火车咔嗒驶过'),
    'train_whistle': ('place.train_whistle', 1, -26, NEAR, 'Toy train whistles', '玩具火车鸣笛'),
    'music_peace_loop': ('music.music_peace_loop', 1, None, EAR, None, None),
    'music_war_loop': ('music.music_war_loop', 1, None, EAR, None, None),
    'music_menu_loop': ('music.music_menu_loop', 1, None, EAR, None, None),
}
MUSIC = [name for name in EVENTS if name.startswith('music_')]
STEMS = ['music_peace_loop', 'music_war_loop']
LOOPS = [name for name in EVENTS if name.endswith('_loop')]
# played right at the ear: with two channels the game doesn't place them
STEREO = [name for name, row in EVENTS.items() if row[3] is None]
STREAM = MUSIC + ['night_loop']
# what doesn't begin with a blow: a whirl, a voice, a roll that swells, a breath
SOFT = {'sling', 'begin', 'cat_stirs', 'burns', 'fall_mouse', 'train_whistle', *(f'{say}_{name}' for say in ('reply', 'go') for name in ('gatherer', 'swordmouse', 'slinger', 'ram', 'mouse_king', 'cannon', 'robot'))}
# Vorbis quality where it is not 6
QUALITY = {'night_loop': 3, 'music_menu_loop': 5, 'music_peace_loop': 5}


def files_of(event):
    """The files of an event, without their ending."""
    many = EVENTS[event][1]
    return [f'{event}{k + 1}' for k in range(many)] if many > 1 else [event]


def make(event, k):
    """The sound itself: variant k of an event, at its loudness."""
    where, many, loud, *_ = EVENTS[event]
    module, function = where.split('.')
    what = getattr(__import__(module), function)
    if module == 'replies':
        x = what(k, event.startswith('go_'))
    else:
        x = what(k) if many > 1 else what()
    if event in STEREO and x.ndim == 1:
        x = np.stack([x, x], 1)
    if loud is None:
        return x
    if event in LOOPS:
        x = x * s.db(loud - s.loudness(x))
        high = s.true_peak(x)
        # round the ring, so that no join comes of it
        return x if high < s.db(-3) else s.ring_ceiling(x, s.db(-3))
    if event not in SOFT:
        x = x[s.onset(x, 0.04, 0.05):]
    # no blow stands more than 22 dB out of its own loudness, or it would prick when it comes for the hundredth time
    return s.master(x, loud, min(-3.0, loud + 22), 3.0)


def write_tables():
    out, words = {}, {'en_us': {}, 'zh_cn': {}}
    for event, (_, _, _, far, english, chinese) in EVENTS.items():
        row = {}
        if english:
            row['subtitle'] = f'{SPACE}.subtitle.{event}'
            words['en_us'][row['subtitle']], words['zh_cn'][row['subtitle']] = english, chinese
        row['sounds'] = []
        for name in files_of(event):
            sound = {'name': f'{SPACE}:{name}'}
            if far:
                sound['attenuation_distance'] = far
            if event in STREAM:
                sound['stream'] = True
            row['sounds'].append(sound)
        out[event] = row
    for path, table in ((TABLE, out), (WORDS, words)):
        with open(path, 'w', encoding='utf-8', newline='\n') as file:
            file.write(json.dumps(table, indent=2, ensure_ascii=False) + '\n')
