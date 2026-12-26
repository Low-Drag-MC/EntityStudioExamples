"""What the player hits. Every note is one that is really played: section by section the most interesting stem is followed,
the others only fill where it is silent. Easy takes the strong beats, hard nearly everything.

Which notes are taken is decided bar by bar by how strong they stand in the bar; which lane each gets is then searched for the
whole song at once, so that lanes go up and down with the melody and every stretch lies well in two hands.
"""
import numpy as np

LEVELS = {
    # notes a second, least gap between two notes, shortest note that is held, least gap after a hold, share of doubles
    'easy': dict(rate=1.36, gap=0.36, held=0.60, after=0.22, doubles=0.0, reach=0.0),
    'normal': dict(rate=2.62, gap=0.17, held=0.555, after=0.13, doubles=0.035, reach=0.0),
    'hard': dict(rate=4.75, gap=0.104, held=0.555, after=0.12, doubles=0.09, reach=1.0),
}
FIRST, LAST = 2.05, 1.55
DRUM_LANE = {'crash': 3, 'tom1': 3, 'tom2': 2, 'snare': 2, 'tom3': 1, 'kick': 0.5, 'tom4': 0, 'stick': 2}
DRUM_WORTH = {'crash': 0.5, 'snare': 0.35, 'tom1': 0.3, 'tom2': 0.3, 'tom3': 0.3, 'tom4': 0.3, 'kick': 0.15, 'stick': 0.0}


def strength(beat):
    """How strongly a moment stands in its bar."""
    part = round((beat % 4) * 12) % 48
    if part % 12 == 0:
        return (1.0, 0.72, 0.85, 0.72)[part // 12]
    if part % 6 == 0:
        return 0.45
    if part % 4 == 0:
        return 0.42 if part % 12 == 8 else 0.25
    return 0.2


def candidates(score, heard):
    """All stems' notes as dicts, one per stem and moment."""
    r = lambda t: round(float(t), 3)
    beats = {r(score.seconds(row[0])): row[0] for part in score.parts.values() for row in part}
    loud = {}
    for part, rows in score.parts.items():
        for row in rows:
            key = part, r(score.seconds(row[0]))
            loud[key] = max(loud.get(key, 0), row[3] if len(row) > 3 else row[2])
    out = []
    for stem in ('voice', 'guitar', 'bass'):
        for t, long, midi, *word in heard[stem]:
            worth = strength(beats[t]) + 0.22 * min(long, 1.0) + (0.12 if word and word[0] == 'solo' else 0)
            if stem == 'bass' and long < 0.09:
                worth -= 0.2
            out.append(dict(t=t, beat=beats[t], stem=stem, long=long if stem != 'bass' else 0, high=midi, worth=worth, kind=word[0] if word else ''))
    best = {}
    for t, piece, hard in score.hits():
        piece = {'rim': 'snare', 'flam': 'snare', 'buzz': 'snare', 'crash2': 'crash', 'china': 'crash', 'count': 'stick'}.get(piece, piece)
        if piece in DRUM_WORTH and hard >= 0.5 and (piece != 'stick' or t > 4):
            worth = strength(beats[r(t)]) + DRUM_WORTH[piece] * hard
            if r(t) not in best or worth > best[r(t)]['worth']:
                best[r(t)] = dict(t=r(t), beat=beats[r(t)], stem='drums', long=0, high=DRUM_LANE[piece], worth=worth, kind=piece)
    return out + list(best.values())


def pick(score, everything, level):
    """Chooses the notes of one level, bar by bar."""
    rule = LEVELS[level]
    chosen = []
    end = score.length - LAST
    owed = 0.0
    for bar in range(score.bars + 1):
        section = [x for x in score.sections if x['bar'] <= bar][-1]
        here = [x for x in everything if bar * 4 - 1e-6 <= x['beat'] < bar * 4 + 4 - 1e-6 and FIRST <= x['t'] <= end]
        # what a quiet bar couldn't give is only owed for a moment
        owed = min(owed, 1.0) + rule['rate'] * (0.72 + 0.4 * section['energy']) * score.spb * 4
        want = max(1, round(owed))
        taken = []

        def free(x, first):
            for y in chosen[-12:] + taken:
                if abs(x['t'] - y['t']) < rule['gap']:
                    return False
                # nothing else while a finger is down, until there are fingers to spare
                if rule['reach'] == 0 and first > 0 and y['t'] < x['t'] < y['t'] + min(y['long'], 1.2) - 0.1 and y['long'] >= rule['held']:
                    return False
            return True

        for rank, stem in enumerate(section['lead']):
            for x in sorted((x for x in here if x['stem'] == stem), key=lambda x: (-round(x['worth'], 3), x['t'])):
                if len(taken) >= want - (level == 'easy' and rank > 0 and want > 2):
                    break
                if free(x, rank):
                    taken.append(x)
        owed -= len(taken)
        chosen += sorted((dict(x) for x in taken), key=lambda x: x['t'])
    return sorted(chosen, key=lambda x: x['t'])


def hold(notes, level, length):
    """Turns long notes of the voice and the guitar into holds that end before they are in the way."""
    rule = LEVELS[level]
    for k, x in enumerate(notes):
        x['hold'] = 0.0
        if x['stem'] not in ('voice', 'guitar') or x['long'] < rule['held'] or x['kind'] == 'riff' and x['long'] < 0.7:
            continue
        until = x['t'] + x['long'] - 0.05
        for y in notes[k + 1:]:
            if y['t'] > until + rule['after']:
                break
            if rule['reach'] == 0 or y['stem'] == x['stem']:
                until = min(until, y['t'] - rule['after'])
                break
        until = min(until, length - LAST)
        if until - x['t'] >= 0.33:
            x['hold'] = round(until - x['t'], 3)
    return notes


def wishes(notes):
    """Where on the four lanes each note would like to be: by its height among its neighbours of the same two bars."""
    for x in notes:
        if x['stem'] == 'drums':
            x['wish'] = x['high']
            continue
        window = int(x['beat'] // 8)
        near = sorted({y['high'] for y in notes if y['stem'] == x['stem'] and int(y['beat'] // 8) == window})
        k, rank = len(near), near.index(x['high'])
        x['wish'] = 1.5 if k == 1 else 0.8 + 1.4 * rank if k == 2 else 3 * rank / (k - 1)


def lanes(notes):
    """Searches the lanes of all notes together, keeping the best ways so far."""
    wishes(notes)
    # a way: (cost, lanes so far, (last lane, times in a row), when each lane is free again)
    ways = [(0.0, (), (-1, 0), (0.0,) * 4)]
    for k, x in enumerate(notes):
        t = x['t']
        before = notes[k - 1] if k else None
        gap = t - before['t'] if before else 9
        found = []
        for cost, path, (last, row), free in ways:
            for lane in range(4):
                if t < free[lane]:
                    continue
                c = 1.0 * abs(lane - x['wish'])
                if last >= 0:
                    if lane == last:
                        if gap < 0.3 and row >= 3:
                            continue
                        c += 6 if gap < 0.145 else 1.6 if gap < 0.21 else 0.25 * row if row < 3 else 0.8 * row
                    elif gap < 0.145 and lane // 2 == last // 2:
                        c += 0.5
                    if before['stem'] == x['stem'] and x['stem'] != 'drums':
                        up = np.sign(x['high'] - before['high'])
                        went = np.sign(lane - last)
                        c += 0 if up == went else 1.3 if up * went < 0 else 0.55
                    if before['stem'] == 'drums' == x['stem'] and before['kind'] == x['kind'] and lane != last and gap > 0.25:
                        c += 0.6
                # the hand that holds a note doesn't play another
                if free[lane ^ 1] > t + 0.11:
                    c += 4
                until = list(free)
                until[lane] = t + max(0.125, x['hold'] + 0.115 if x['hold'] else 0)
                found.append((cost + c, path + (lane,), (lane, row + 1 if lane == last else 1), tuple(until)))
        if not found:
            raise ValueError(f'no lane is free at {t}')
        found.sort(key=lambda way: way[0])
        # keep ways that end differently
        ways, seen = [], {}
        for way in found:
            key = way[2], tuple(max(0, round(u - t, 2)) for u in way[3])
            if key not in seen:
                seen[key] = True
                ways.append(way)
            if len(ways) >= 60:
                break
    for x, lane in zip(notes, ways[0][1]):
        x['lane'] = lane
    return notes


def doubles(score, notes, everything, level):
    """Second notes on the hardest accents, from another stem, for the other hand."""
    share = LEVELS[level]['doubles']
    if not share:
        return notes
    budget = int(share * len(notes))
    crash = {x['t'] for x in everything if x['kind'] == 'crash'}
    starts = {x['bar'] * 4 for x in score.sections}
    lead = {}
    for x in everything:
        lead.setdefault(x['t'], []).append(x)
    rows = []
    for k, x in enumerate(notes):
        weight = 3 * (x['beat'] in starts) + 2 * (x['t'] in crash) + strength(x['beat']) + (2 if x['beat'] >= score.bars * 4 - 8 else 0)
        weight += [y for y in score.sections if y['bar'] * 4 <= x['beat']][-1]['energy']
        if x['t'] in crash and strength(x['beat']) > 0.4:
            rows.append((-weight, k))
    extra = []
    for _, k in sorted(rows)[:budget]:
        x = notes[k]
        for lane in ((3 - x['lane']), (3 - x['lane']) ^ 1):
            clear = all(not (y['lane'] == lane and y['t'] - 0.13 < x['t'] < y['t'] + max(0.13, y['hold'] + 0.12)) for y in notes + extra
                        if y is not x)
            # a hand is only free if it doesn't have to jump there
            quick = any(y is not x and 0 < abs(y['t'] - x['t']) < 0.13 for y in notes)
            other = [y for y in lead[x['t']] if y['stem'] != x['stem']]
            if clear and not quick and other:
                y = min(other, key=lambda y: ('drums', 'guitar', 'voice', 'bass').index(y['stem']))
                extra.append(dict(y, lane=lane, hold=0.0))
                break
    return sorted(notes + extra, key=lambda x: (x['t'], x['lane']))


def make(score, heard):
    everything = candidates(score, heard)
    out = {}
    for level in LEVELS:
        notes = lanes(hold(pick(score, everything, level), level, score.length))
        notes = doubles(score, notes, everything, level)
        out[level] = [[x['t'], int(x['lane']), x['hold'] or 0, x['stem']] for x in notes]
    return out
