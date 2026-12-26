"""Every sound event of Clutch: who makes it, how loud it is, how far it is heard, what the subtitle says."""
import json
import os

import numpy as np

import sound as s

SPACE = 'es_examples_claw'
SOUNDS = os.path.join(s.ROOT, 'src', 'main', 'resources_ai_playground', 'assets', SPACE, 'sounds')
TABLE = os.path.join(os.path.dirname(SOUNDS), 'sounds.json')
WORDS = os.path.join(s.WORK, 'subtitles.json')

NEAR, EAR = 16, None

# name: (module.function, how many variants, loudness, heard over so many blocks or None at the ear, English, Chinese)
# The loudness is that of the loudest 0.4 s for what ends, and of the whole for loops, in LUFS. What comes with every try is softest; the
# motor is louder than that because the game plays it at a third of its volume and less.
EVENTS = {
    'coin': ('machine.coin', 3, -24, NEAR, 'A coin drops in', '硬币投入'),
    'motor': ('machine.motor', 1, -18, NEAR, 'The claw drives', '爪子移动'),
    'drop': ('machine.drop', 2, -25, NEAR, 'Clutch goes down: hup!', '爪爪下降：嘿哟！'),
    'close': ('machine.close', 3, -26.5, NEAR, 'The claw closes', '爪子合拢'),
    'gripped': ('calls.gripped', 3, -25, NEAR, 'Clutch chirps: got it', '爪爪欢叫：抓住了'),
    'slipped': ('calls.slipped', 3, -24.5, NEAR, 'A toy slips. Clutch: oh', '娃娃滑落，爪爪：哦'),
    'empty': ('calls.empty', 3, -26, NEAR, 'Clutch comes up empty and sighs', '爪爪扑了个空，叹气'),
    'release': ('machine.release', 2, -29, NEAR, 'The claw opens', '爪子松开'),
    'won': ('calls.won', 2, -20.5, NEAR, 'A toy falls through the chute', '娃娃落入出口'),
    'double': ('calls.double', 1, -19.5, NEAR, 'Two at once!', '一次两个！'),
    'pays': ('machine.pays', 3, -26, NEAR, 'Coins pour out', '硬币倒出'),
    'nudge': ('machine.nudge', 3, -24, NEAR, 'The machine is bumped', '机器被撞了一下'),
    'tilt': ('machine.tilt', 1, -21.5, NEAR, 'Tilt alarm. Clutch is offended', '倾斜警报，爪爪生气了'),
    'happening': ('calls.happening', 1, -22, NEAR, 'The sign flickers', '招牌闪烁'),
    'refill': ('toys.refill', 2, -31, NEAR, 'Toys tumble in', '娃娃倒进机器'),
    'big': ('toys.big', 1, -19.5, NEAR, 'The Big One flops down and roars', '大家伙落下，吼了一声'),
    'beat': ('calls.beat', 1, -22, NEAR, 'Cheering beat', '加油的节拍'),
    'clap': ('calls.clap', 5, -25, NEAR, 'Everybody claps', '大家一起拍手'),
    'misclap': ('calls.misclap', 2, -28, NEAR, 'A clap out of time', '拍错了'),
    'placed': ('calls.placed', 2, -24, NEAR, 'A toy is put on the shelf', '娃娃上架'),
    'sold': ('machine.sold', 2, -23, NEAR, 'The change machine gulps', '兑币机咕咚一声'),
    'full': ('calls.full', 1, -17, NEAR, 'The shelf is full: fanfare', '架子满了，乐队齐鸣'),
    'broke': ('calls.broke', 1, -21, NEAR, 'The machine winds down', '机器慢慢停下'),
    'anew': ('calls.anew', 1, -22, NEAR, 'A new round', '新的一局'),
    'surprise': ('calls.surprise', 2, -22, NEAR, 'The capsule opens', '扭蛋打开'),
    'slurp': ('machine.slurp', 2, -25, NEAR, 'The chute slurps', '出口吸溜一声'),
    'squeak': ('toys.squeak', 6, -27, NEAR, 'A toy squeaks', '娃娃吱吱叫'),
    'throw': ('toys.throw', 3, -30, NEAR, 'A toy flies', '娃娃飞出'),
    'catch': ('toys.catch', 3, -28, NEAR, 'A toy is caught', '接住娃娃'),
    'land': ('toys.land', 4, -28, NEAR, 'A toy lands', '娃娃落地'),
    'ui': ('calls.ui', 2, -30, EAR, None, None),
    'look': ('calls.look', 4, -30, NEAR, 'Clutch wonders: mm?', '爪爪好奇：嗯？'),
    'proud': ('calls.proud', 2, -25, NEAR, 'Clutch trills proudly', '爪爪得意地哼唱'),
    'sulk': ('calls.sulk', 2, -26, NEAR, 'Clutch grumbles', '爪爪生闷气'),
    'pot_loop': ('calls.pot_loop', 1, -38, EAR, None, None),
    'music': ('music.music', 1, None, EAR, None, None),
    'music_big_loop': ('music.music_big_loop', 1, None, EAR, None, None),
}
MUSIC = ['music', 'music_big_loop']
LOOPS = [*MUSIC, 'motor', 'pot_loop']
# played right at the ear: with two channels the game doesn't place them
STEREO = [name for name, row in EVENTS.items() if row[3] is None]
STREAM = [*MUSIC, 'pot_loop']
# what doesn't begin with a blow: a voice, a breath, moving air
SOFT = {'empty', 'look', 'proud', 'sulk', 'gripped', 'throw', 'slurp'}
# Vorbis quality where it is not 6
QUALITY = {'pot_loop': 4}


def files_of(event):
    """The files of an event, without their ending."""
    many = EVENTS[event][1]
    return [f'{event}{k + 1}' for k in range(many)] if many > 1 else [event]


def make(event, k):
    """The sound itself: variant k of an event, at its loudness."""
    where, many, loud, *_ = EVENTS[event]
    module, function = where.split('.')
    module = __import__(module)
    if hasattr(module, 'afresh'):
        module.afresh()
    what = getattr(module, function)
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
    for path, table in ((TABLE, out), (WORDS, words)):
        with open(path, 'w', encoding='utf-8', newline='\n') as file:
            file.write(json.dumps(table, indent=2, ensure_ascii=False) + '\n')
