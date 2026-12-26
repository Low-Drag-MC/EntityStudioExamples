"""Every sound event of The Sea in a Bottle: who makes it, how loud it is, how far it is heard, what the subtitle says."""
import json
import os

import numpy as np

import sound as s

SPACE = 'es_examples_fishing'
SOUNDS = os.path.join(s.ROOT, 'src', 'main', 'resources_ai_playground', 'assets', SPACE, 'sounds')
TABLE = os.path.join(os.path.dirname(SOUNDS), 'sounds.json')
WORDS = os.path.join(s.WORK, 'subtitles.json')

NEAR, OLD, EAR = 24, 64, None

# name: (module.function, how many variants, loudness, heard over so many blocks or None at the ear, English, Chinese)
# The loudness is that of the loudest 0.4 s for what ends, and of the whole for loops, in LUFS. What is heard all evening is softest; the boat
# knocks louder than that because the game plays it at a third of its volume and less.
EVENTS = {
    'cast': ('tackle.cast', 3, -26, NEAR, 'The line is cast', '抛竿'),
    'plop': ('tackle.plop', 4, -26, NEAR, 'The lure falls into the water', '鱼饵入水'),
    'nibble': ('tackle.nibble', 4, -27, NEAR, 'Something plucks at the line', '有东西在轻轻扯线'),
    'bite': ('tackle.bite', 3, -20.5, NEAR, 'A bite: the bell rings!', '咬钩了，铃响了！'),
    'scared': ('tackle.scared', 2, -25, NEAR, 'The fish darts off', '鱼受惊窜走'),
    'spat': ('tackle.spat', 2, -24.5, NEAR, 'It spits the lure out', '它把鱼饵吐了出来'),
    'hooked': ('tackle.hooked', 3, -20.5, NEAR, 'The hook sits', '钩住了'),
    'reel_loop': ('tackle.reel_loop', 1, -28, NEAR, 'The reel clicks', '渔轮咔嗒作响'),
    'run_loop': ('tackle.run_loop', 1, -24.5, NEAR, 'Line runs off the reel', '渔线飞快放出'),
    'strain_loop': ('tackle.strain_loop', 1, -24, NEAR, 'The line creaks', '渔线绷得吱吱响'),
    'leaps': ('boat.leaps', 3, -22, NEAR, 'A fish leaps', '鱼跃出水面'),
    'falls': ('boat.falls', 3, -21, NEAR, 'A fish falls back', '鱼落回水中'),
    'snaps': ('tackle.snaps', 2, -19, NEAR, 'The line snaps', '渔线断了'),
    'catch': ('calls.catch', 2, -20, NEAR, 'A fish is aboard', '鱼上船了'),
    'new_kind': ('calls.new_kind', 1, -19, NEAR, 'A kind that was not in the album!', '图鉴里没有的新鱼！'),
    'record': ('calls.record', 1, -21.5, NEAR, 'Heavier than any before!', '打破重量纪录！'),
    'flops': ('boat.flops', 6, -26, NEAR, 'A fish flops', '鱼在扑腾'),
    'stroke': ('boat.stroke', 5, -26.5, NEAR, 'Oars dip in', '划桨'),
    'bump': ('boat.bump', 3, -17, NEAR, 'The boat knocks against something', '船撞上了什么'),
    'splash': ('boat.splash', 4, -20, NEAR, 'Water splashes', '水花四溅'),
    'wade': ('boat.wade', 4, -29, NEAR, 'Wet planks creak', '湿木板上的脚步'),
    'inks': ('boat.inks', 2, -22, NEAR, 'The squid squirts', '鱿鱼喷墨'),
    'weighed': ('boat.weighed', 2, -24, NEAR, 'A fish on the scales', '给鱼过秤'),
    'bought': ('boat.bought', 2, -23.5, NEAR, 'Pearls over the counter', '珍珠推过柜台'),
    'page': ('boat.page', 3, -30, NEAR, 'A page turns', '翻页'),
    'clicks': ('boat.clicks', 2, -30, EAR, None, None),
    'lure': ('tackle.lure', 2, -27.5, NEAR, 'Another lure is put on', '换上另一只鱼饵'),
    'storm_comes': ('old.storm_comes', 1, -18, EAR, 'The light goes. The glass groans', '天光暗下，玻璃呻吟'),
    'roars': ('old.roars', 3, -15.5, OLD, 'The Old One calls from below', '老家伙在水下长鸣'),
    'aims': ('old.aims', 2, -17, OLD, 'The Old One turns towards the boat', '老家伙转向小船'),
    'rams': ('old.rams', 2, -13.5, OLD, 'The Old One rams the boat', '老家伙撞上小船'),
    'misses': ('old.misses', 2, -17, OLD, 'The Old One goes past', '老家伙擦身而过'),
    'dives': ('old.dives', 2, -16.5, OLD, 'The Old One dives', '老家伙下潜'),
    'breach': ('old.breach', 1, -15, EAR, 'The Old One leaps over the boat', '老家伙跃过小船'),
    'crash': ('old.crash', 1, -12.5, EAR, 'The Old One falls back into the sea', '老家伙砸回海里'),
    'sinks': ('old.sinks', 1, -17, EAR, 'The boat goes down', '小船沉没'),
    'plucked': ('old.plucked', 1, -20.5, EAR, 'A cork pops: the message', '瓶塞弹开：信取出来了'),
    'gives': ('old.gives', 1, -18, OLD, 'The Old One goes home', '老家伙回家了'),
    'dawn': ('music.dawn', 1, -19, EAR, 'The glass takes colour', '玻璃染上晨光'),
    'broke': ('calls.broke', 1, -21, EAR, 'The boat is lost', '小船没了'),
    'won': ('calls.won', 1, -19, EAR, 'The voyage is done', '航程圆满'),
    'thunder': ('old.thunder', 4, -19, OLD, 'Thunder behind the glass', '玻璃外的雷声'),
    'lap_loop': ('place.lap_loop', 1, -38, EAR, None, None),
    'waves_loop': ('place.waves_loop', 1, -28, EAR, None, None),
    'rain_loop': ('place.rain_loop', 1, -34, EAR, None, None),
    'wind_loop': ('place.wind_loop', 1, -33, EAR, None, None),
    'lamp_loop': ('place.lamp_loop', 1, -38, NEAR, None, None),
    'light_loop': ('old.light_loop', 1, -27, OLD, 'A light hums', '灯塔嗡鸣'),
    'music': ('music.music', 1, None, EAR, None, None),
    'music_storm': ('music.music_storm', 1, None, EAR, None, None),
    'music_dawn': ('music.music_dawn', 1, None, EAR, None, None),
}
# the code calls it so
ALSO = {'click': 'clicks'}
MUSIC = ['music', 'music_storm', 'music_dawn']
LOOPS = [*MUSIC, *(name for name in EVENTS if name.endswith('_loop'))]
# played right at the ear: with two channels the game doesn't place them
STEREO = [name for name, row in EVENTS.items() if row[3] is None and name != 'clicks']
# what is longer than ten seconds
STREAM = [*MUSIC, 'lap_loop', 'waves_loop', 'rain_loop', 'wind_loop']
# what doesn't begin with a blow: a voice, a breath, moving air, a chord that opens
SOFT = {'page', 'thunder', 'roars', 'aims', 'misses', 'gives', 'dawn', 'storm_comes', 'new_kind', 'broke', 'won', 'breach'}
# Vorbis quality where it is not 6
QUALITY = {'music': 5, 'music_storm': 5, 'music_dawn': 5, 'lap_loop': 4, 'waves_loop': 3, 'rain_loop': 3, 'wind_loop': 4, 'lamp_loop': 4}


def files_of(event):
    """The files of an event, without their ending."""
    many = EVENTS[event][1]
    return [f'{event}{k + 1}' for k in range(many)] if many > 1 else [event]


def make(event, k):
    """The sound itself: variant k of an event, at its loudness."""
    where, many, loud, *_ = EVENTS[event]
    module, function = where.split('.')
    what = getattr(__import__(module), function)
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
    # no blow stands more than 21 dB out of its own loudness, or it would prick when it comes for the hundredth time
    return s.master(x, loud, min(-3.0, loud + 21), 3.0)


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
    for name, event in ALSO.items():
        out[name] = out[event]
    for path, table in ((TABLE, out), (WORDS, words)):
        with open(path, 'w', encoding='utf-8', newline='\n') as file:
            file.write(json.dumps(table, indent=2, ensure_ascii=False) + '\n')
