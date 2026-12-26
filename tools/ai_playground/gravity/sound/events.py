"""Every sound event of This Side Up: who makes it, how it is stored, how far it is heard, what the subtitle says."""
import json
import os

import sound as s

SPACE = 'es_examples_gravity'
SOUNDS = os.path.join(s.ROOT, 'src', 'main', 'resources_ai_playground', 'assets', SPACE, 'sounds')
TABLE = os.path.join(os.path.dirname(SOUNDS), 'sounds.json')
WORDS = os.path.join(s.WORK, 'subtitles.json')

# name: (module.function, how many variants or 0 for one, heard over so many blocks or None on both ears, English, Chinese)
EVENTS = {
    'pulse': ('guns.pulse', 3, 48, 'Pulse gun pings', '青花铳：叮'),
    'pulse_hit': ('guns.pulse_hit', 3, 32, 'China chips', '瓷片崩落'),
    'orb': ('guns.orb', 0, 48, 'Orb gun thumps', '釉浆炮：嗵'),
    'orb_burst': ('guns.orb_burst', 0, 48, 'Glue ball bursts', '釉浆球爆开'),
    'orb_ready': ('guns.orb_ready', 0, 24, 'Orb gun is ready', '釉浆炮就绪'),
    'tether_take': ('guns.tether_take', 0, 32, 'Gold thread zips tight', '金线收紧'),
    'tether_loop': ('guns.tether_loop', 0, 24, 'Gold thread hums', '金线嗡鸣'),
    'tether_throw': ('guns.tether_throw', 0, 48, 'Gold thread flings', '金线甩出'),
    'tether_miss': ('guns.tether_miss', 0, 24, 'Gold thread snaps back', '金线落空'),
    'draw': ('guns.draw', 3, 16, 'Brass clicks', '黄铜咔嗒'),
    'panel': ('things.panel', 0, 64, 'Panel rings', '方向板鸣响'),
    'turn': ('things.turn', 0, 64, 'Gravity turns', '重力翻转'),
    'landed': ('things.landed', 0, 64, 'Things settle', '万物落定'),
    'charged': ('things.charged', 0, 64, 'Panels are ready', '方向板就绪'),
    'room_loop': ('things.room_loop', 0, None, 'Room hums', '房间低鸣'),
    'gust_loop': ('things.gust_loop', 0, 32, 'Air rushes past', '风声掠耳'),
    'step': ('foes.step', 4, 24, 'China foot steps', '瓷足踏地'),
    'windup': ('foes.windup', 0, 32, 'Cleaver is raised', '举起瓷刀'),
    'strike': ('foes.strike', 0, 32, 'Cleaver strikes', '瓷刀劈下'),
    'tumble': ('foes.tumble', 3, 48, 'Vase tumbles', '花瓶翻滚'),
    'crack': ('foes.crack', 3, 48, 'China cracks', '瓷器开裂'),
    'smash': ('smashes.smash', 4, 64, 'Vase smashes', '花瓶摔碎'),
    'rise': ('foes.rise', 0, 32, 'Straw rustles', '稻草窸窣'),
    'teapot_loop': ('foes.teapot_loop', 0, 20, 'Teapot simmers', '茶壶微沸'),
    'whistle': ('foes.whistle', 0, 40, 'Teapot whistles', '茶壶鸣笛'),
    'spit': ('foes.spit', 2, 40, 'Teapot spits', '茶壶喷茶'),
    'scald': ('foes.scald', 2, 32, 'Hot tea hisses', '热茶嘶响'),
    'teapot_smash': ('smashes.teapot_smash', 2, 64, 'Teapot smashes', '茶壶摔碎'),
    'urn_step': ('foes.urn_step', 2, 64, 'General Urn stomps', '瓮将军踏步'),
    'urn_roar': ('foes.urn_roar', 0, 64, 'General Urn roars', '瓮将军咆哮'),
    'urn_slam': ('foes.urn_slam', 0, 64, 'General Urn slams', '瓮将军猛砸'),
    'urn_crack': ('smashes.urn_crack', 2, 64, 'General Urn cracks', '瓮将军开裂'),
    'urn_smash': ('smashes.urn_smash', 0, 80, 'General Urn smashes', '瓮将军粉碎'),
    'crate': ('things.crate', 3, 32, 'Crate knocks', '木箱磕碰'),
    'barrel': ('things.barrel', 2, 32, 'Barrel knocks', '漆桶磕碰'),
    'fuse_loop': ('things.fuse_loop', 0, 32, 'Fuse fizzes', '引线嘶燃'),
    'firework': ('things.firework', 2, 64, 'Fireworks burst', '烟花炸开'),
    'shards': ('things.shards', 3, 24, 'Shards tinkle', '碎瓷叮当'),
    'hurt': ('things.hurt', 2, 32, 'Player is hurt', '玩家受伤'),
    'down': ('things.down', 0, 32, 'Player falls to their knees', '玩家跪倒'),
    'heal': ('things.heal', 0, 32, 'Health returns', '生命恢复'),
    'jump': ('things.jump', 0, 16, 'Player jumps', '玩家跳跃'),
    'land': ('things.land', 2, 24, 'Player lands', '玩家落地'),
    'wave': ('jingles.wave', 0, None, 'Gong: a wave comes', '锣响：新一波来袭'),
    'clear': ('jingles.clear', 0, None, 'Wave is cleared', '本波肃清'),
    'won': ('jingles.won', 0, None, 'Victory tune', '胜利乐曲'),
    'lost': ('jingles.lost', 0, None, 'Tune falls apart', '曲不成调'),
    'hit': ('jingles.hit', 0, 16, None, None),
    'kill': ('jingles.kill', 0, 16, None, None),
    'gravity_kill': ('jingles.gravity_kill', 0, 16, None, None),
    'count': ('jingles.tally', 0, 16, None, None),
    'music_calm': ('music.calm', 0, None, None, None),
    'music_fight': ('music.fight', 0, None, None, None),
    'music_danger': ('music.danger', 0, None, None, None),
}
# the three sounds of `draw` belong to one gun each, so they can also be called by the gun
MORE = {'draw_pulse': ('draw', 1), 'draw_orb': ('draw', 2), 'draw_tether': ('draw', 3)}
LOOPS = [name for name in EVENTS if name.endswith('_loop') or name.startswith('music_')]
MUSIC = [name for name in EVENTS if name.startswith('music_')]
STEREO = MUSIC + ['room_loop', 'wave', 'clear', 'won', 'lost']
# Vorbis quality where it is not 7
QUALITY = {'music_calm': 5, 'music_fight': 5, 'music_danger': 5, 'room_loop': 4, 'won': 6, 'lost': 6}


def files_of(event):
    """The files of an event, without their ending."""
    if event in MORE:
        name, k = MORE[event]
        return [f'{name}{k}']
    many = EVENTS[event][1]
    return [f'{event}{k + 1}' for k in range(many)] if many else [event]


def make(event, k):
    """The sound itself: variant k of an event."""
    module, function = EVENTS[event][0].split('.')
    what = getattr(__import__(module), function)
    return what(k) if EVENTS[event][1] else what()


def write_tables():
    out, words = {}, {'en_us': {}, 'zh_cn': {}}
    for event in [*EVENTS, *MORE]:
        _, _, far, english, chinese = EVENTS[MORE[event][0] if event in MORE else event]
        row = {}
        if english:
            row['subtitle'] = f'{SPACE}.subtitle.{MORE[event][0] if event in MORE else event}'
            if event not in MORE:
                words['en_us'][row['subtitle']], words['zh_cn'][row['subtitle']] = english, chinese
        row['sounds'] = []
        for name in files_of(event):
            sound = {'name': f'{SPACE}:{name}'}
            if far:
                sound['attenuation_distance'] = far
            if event in LOOPS:
                sound['stream'] = False
            row['sounds'].append(sound)
        out[event] = row
    for path, table in ((TABLE, out), (WORDS, words)):
        with open(path, 'w', encoding='utf-8', newline='\n') as file:
            file.write(json.dumps(table, indent=2, ensure_ascii=False) + '\n')
