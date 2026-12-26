"""Every sound event of The Hill That Walks: who makes it, how it is stored, how far it is heard, what the subtitle says."""
import json
import os

import sound as s

SPACE = 'es_examples_colossus'
SOUNDS = os.path.join(s.ROOT, 'src', 'main', 'resources_ai_playground', 'assets', SPACE, 'sounds')
TABLE = os.path.join(os.path.dirname(SOUNDS), 'sounds.json')
WORDS = os.path.join(s.WORK, 'subtitles.json')

# name: (module.function, how many variants or 0 for one, heard over so many blocks or None on both ears, English, Chinese)
EVENTS = {
    # the giant
    'step': ('giant.step', 4, 64, 'The hill walks', '山在行走'),
    'stomp': ('giant.stomp', 2, 64, 'The hill stomps', '山重重踏下'),
    'heave': ('giant.heave', 3, 48, 'Stones strain', '山石蓄力'),
    'slam': ('giant.slam', 2, 64, 'Stone fist slams down', '石拳砸落'),
    'pull_free': ('giant.pull_free', 0, 48, 'Stone fist tears free', '石拳拔出泥土'),
    'sweep': ('giant.sweep', 2, 48, 'Stone arm sweeps past', '石臂横扫'),
    'swat': ('giant.swat', 0, 48, 'Stone claps on stone', '石掌拍击'),
    'rock_pick': ('giant.rock_pick', 0, 48, 'Boulder is torn out', '巨石被拔起'),
    'rock_throw': ('giant.rock_throw', 2, 48, 'Boulder flies', '巨石掷出'),
    'rock_land': ('giant.rock_land', 3, 64, 'Boulder bursts', '巨石碎裂'),
    'shake': ('giant.shake', 2, 64, 'The hill shakes itself', '山在抖动身躯'),
    'roar': ('giant.roar', 2, 64, 'The hill cries out', '山在悲鸣'),
    'groan': ('giant.groan', 3, 64, 'The hill groans', '山在低吟'),
    'knee': ('giant.knee', 2, 64, 'The hill sinks to its knee', '山跪倒在地'),
    'wake': ('giant.wake', 0, 64, 'The hill wakes', '山苏醒了'),
    'fall': ('giant.fall', 0, 64, 'The hill falls', '山轰然倒下'),
    'lies_down': ('giant.lies_down', 0, 64, 'The hill lies down', '山安然卧下'),
    'breath': ('giant.breath', 3, 48, 'The hill breathes', '山在呼吸'),
    'creak_loop': ('giant.creak_loop', 0, 48, 'Stones and roots creak', '山石与树根吱嘎作响'),
    # whoever climbs it
    'grab': ('climber.grab', 3, 16, 'Hands grip moss', '抓住苔藓'),
    'hop': ('climber.hop', 2, 16, 'Climber leaps', '攀爬者跃起'),
    'slip': ('climber.slip', 2, 16, 'Climber slips', '攀爬者打滑'),
    'roll': ('climber.roll', 0, 16, 'Climber rolls', '攀爬者翻滚'),
    'land': ('climber.land', 3, 24, 'Climber lands', '攀爬者落地'),
    'hurt': ('climber.hurt', 2, 24, 'Climber is hurt', '攀爬者受伤'),
    'raise': ('climber.raise_', 0, 24, 'Sword gathers light', '剑聚光芒'),
    'plunge': ('climber.plunge', 3, 24, 'Blade pierces the mirror', '剑刺入铜镜'),
    'clang': ('climber.clang', 2, 24, 'Blade glances off', '剑被弹开'),
    'seal_breaks': ('climber.seal_breaks', 0, 24, 'Mirror bursts', '铜镜崩裂'),
    'tired': ('climber.tired', 0, 16, 'Heart pounds', '心跳沉重'),
    'struck_down': ('climber.struck_down', 0, 24, 'Climber is struck down', '攀爬者被击倒'),
    'won': ('place.won', 0, 24, 'The hill is at peace', '山归于安宁'),
    'climb': ('climber.climb', 4, 16, None, None),
    'wind_high_loop': ('climber.wind_high_loop', 0, 16, 'Wind blows on high', '高处风声呼啸'),
    'seal_hum_loop': ('climber.seal_hum_loop', 0, 16, 'Mirror hums', '铜镜嗡鸣'),
    'bloom': ('place.bloom', 0, 24, 'Flowers open', '百花绽放'),
    # the valley
    'valley_loop': ('place.valley_loop', 0, None, None, None),
    'music_still': ('music.music_still', 0, None, None, None),
    'music_awake': ('music.music_awake', 0, None, None, None),
    'music_climb': ('music.music_climb', 0, None, None, None),
    'music_last': ('music.music_last', 0, None, None, None),
    'music_rest': ('music.music_rest', 0, None, None, None),
}
MUSIC = [name for name in EVENTS if name.startswith('music_')]
STEMS = [name for name in MUSIC if name != 'music_rest']
LOOPS = [name for name in EVENTS if name.endswith('_loop')] + STEMS
STEREO = MUSIC + ['valley_loop']
# Vorbis quality where it is not 7
QUALITY = {**{name: 5 for name in MUSIC}, 'valley_loop': 4, 'won': 8}


def files_of(event):
    """The files of an event, without their ending."""
    many = EVENTS[event][1]
    return [f'{event}{k + 1}' for k in range(many)] if many else [event]


def make(event, k):
    """The sound itself: variant k of an event."""
    module, function = EVENTS[event][0].split('.')
    what = getattr(__import__(module), function)
    return what(k) if EVENTS[event][1] else what()


def write_tables():
    out, words = {}, {'en_us': {}, 'zh_cn': {}}
    for event, (_, _, far, english, chinese) in EVENTS.items():
        row = {}
        if english:
            row['subtitle'] = f'subtitles.{SPACE}.{event}'
            words['en_us'][row['subtitle']], words['zh_cn'][row['subtitle']] = english, chinese
        row['sounds'] = []
        for name in files_of(event):
            sound = {'name': f'{SPACE}:{name}'}
            if far:
                sound['attenuation_distance'] = far
            if event in MUSIC:
                sound['stream'] = True
            row['sounds'].append(sound)
        out[event] = row
    for path, table in ((TABLE, out), (WORDS, words)):
        with open(path, 'w', encoding='utf-8', newline='\n') as file:
            file.write(json.dumps(table, indent=2, ensure_ascii=False) + '\n')
