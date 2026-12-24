"""Makes the example's sounds: sounds/**.ogg, sounds.json and credits.md, from recordings that are not in the repository.

    python -I tools/cinderfall/build_sounds.py <folder of the recordings> <folder of ffmpeg> [name...] [--sheet folder] [--prune]

What each sound is made of is in sound_recipes.py; where the recordings come from, whose they are and under which licence
in sound_sources.json, by their path in that folder. With names (or their beginnings) only those sounds are made, and
sounds.json and the credits are written for all of them as ever. --sheet draws what came out, a picture a family.
A file there that no recipe makes any more is only told of; --prune deletes those.
Needs numpy, scipy and Pillow.
"""

import argparse
import json
import site
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE)]
sys.path.append(site.getusersitepackages())  # python -I leaves it out

import soundlab as lab
import soundsheet
import sound_recipes as recipes

NAMESPACE = 'es_examples_cinderfall'
ASSETS = HERE.parents[1] / 'src/main/resources/assets' / NAMESPACE


def file_of(name, take):
    return name.replace('.', '/') + f'_{take + 1}'


def made(name, sound):
    """One sound's files, written; what they are for the sheet."""
    out = []
    for take in range(sound.variations):
        samples = sound.render(name, take)
        lab.write(samples, ASSETS / 'sounds' / (file_of(name, take) + '.ogg'), quality=4)
        out.append((f'{name}_{take + 1}', samples))
    return out


def entry(name, sound):
    sounds = []
    for take in range(sound.variations):
        for pitch in (1.0, *sound.pitches):
            one = {'name': f'{NAMESPACE}:{file_of(name, take)}'}
            if sound.volume != 1.0:
                one['volume'] = sound.volume
            if pitch != 1.0:
                one['pitch'] = pitch
            if sound.reach != 16:
                one['attenuation_distance'] = sound.reach
            sounds.append(one)
    return {'subtitle': f'subtitles.{NAMESPACE}.{name}', 'sounds': sounds}


def track_entry(track, name):
    return {'sounds': [{'name': f'{NAMESPACE}:{name.replace(".", "/")}', 'stream': True}]}


def written(path, text):
    path.write_text(text, encoding='utf-8', newline='\n')


def credits():
    """Everyone whose recording is in here, those first whose licence asks for it."""
    sources = json.loads((HERE / 'sound_sources.json').read_text(encoding='utf-8'))
    used = {}
    for name, sound in {**recipes.SOUNDS, **recipes.MUSIC}.items():
        for file in sound.files():
            found = max((p for p in sources if file.startswith(p)), key=len, default=None)
            if found is None:
                raise SystemExit(f'{file} (in {name}) is not in sound_sources.json')
            used.setdefault(found, set()).add(name)
    asking, free = [], []
    for path, names in used.items():
        s = sources[path]
        line = f'- "{s["title"]}" by {s["author"]}, {s["licence"]}, <{s["url"]}>. In: {", ".join(sorted(names))}.'
        if s.get('note'):
            line += ' ' + s['note']
        (free if s['licence'].startswith('CC0') else asking).append(line)
    licences = sorted({(sources[p]['licence'], sources[p]['licence_url']) for p in used})
    return '\n'.join([
        '# Sounds and music',
        '',
        'Every sound here was cut, mixed, filtered or changed in speed out of the recordings below, by',
        '`tools/cinderfall/build_sounds.py` in the source of this mod; the music was cut to length, and to where it',
        'repeats. Changes were made to every one of them.',
        '',
        'Those found at freesound.org/s/ were taken from FSD50K by E. Fonseca et al.,',
        '<https://zenodo.org/records/4060432>, a collection of recordings from there that says of each under which',
        'licence its author gave it: that is the one named here. A page may show a later version of it by now.',
        '',
        '## Under a licence that asks for the author to be named',
        '', *sorted(asking, key=str.lower), '',
        '## Given to the public domain', '', *sorted(free, key=str.lower), '',
        '## The licences', '', *(f'- {name}: <{url}>' for name, url in licences), ''])


def main():
    options = argparse.ArgumentParser()
    options.add_argument('sources', type=Path)
    options.add_argument('ffmpeg', type=Path)
    options.add_argument('names', nargs='*')
    options.add_argument('--sheet', type=Path)
    options.add_argument('--prune', action='store_true')
    given = options.parse_args()
    lab.SOURCES = given.sources
    lab.FFMPEG, lab.FFPROBE = str(given.ffmpeg / 'ffmpeg'), str(given.ffmpeg / 'ffprobe')

    def wanted(name):
        return not given.names or any(name == n or name.startswith(n) for n in given.names)

    families = {}
    for name, sound in recipes.SOUNDS.items():
        if wanted(name):
            families.setdefault(name.split('.')[0], []).extend(made(name, sound))
    for name, track in recipes.MUSIC.items():
        if wanted(name):
            samples = track.render()
            lab.write(samples, ASSETS / 'sounds' / (name.replace('.', '/') + '.ogg'), quality=track.quality,
                      channels=2)
            print(f'{name:28s} {samples.shape[1] / lab.RATE:7.2f} s {lab.programme(samples):6.1f} LUFS, peak '
                  f'{lab.to_db(abs(samples).max()):5.1f}')

    for family, sounds in families.items():
        print(f'\n{family:28s} seconds   loud   peak loudest attack  centre  <80 <250  <1k  <4k  4k+')
        for name, samples in sounds:
            n = soundsheet.numbers(samples)
            print(f'{name:28s} {n["seconds"]:7.2f} {n["loud"]:6.1f} {n["peak"]:6.1f} {n["loudest"]:7.2f} '
                  f'{n["attack"]:6.2f} {n["centre"]:7.0f}  ' + ' '.join(f'{b:4.0f}' for b in n['bands']))
        if given.sheet:
            soundsheet.sheet(sounds, given.sheet / f'{family}.png', columns=7, longest=2.6, height=110)

    entries = {name: entry(name, sound) for name, sound in recipes.SOUNDS.items()}
    entries |= {name: track_entry(track, name) for name, track in recipes.MUSIC.items()}
    written(ASSETS / 'sounds.json', json.dumps(entries, indent=2) + '\n')
    written(ASSETS / 'credits.md', credits())
    kept = {ASSETS / 'sounds' / (file_of(n, t) + '.ogg') for n, s in recipes.SOUNDS.items() for t in range(s.variations)}
    kept |= {ASSETS / 'sounds' / (n.replace('.', '/') + '.ogg') for n in recipes.MUSIC}
    there = set((ASSETS / 'sounds').rglob('*.ogg'))
    for old in sorted(there - kept):
        print('nothing makes', old.relative_to(ASSETS), '- deleted' if given.prune else '- kept, see --prune')
        if given.prune:
            old.unlink()
    for missing in sorted(kept - there):
        print('not made yet:', missing.relative_to(ASSETS))
    print(f'\n{len(there & kept)} files, {sum(f.stat().st_size for f in there & kept) / 1e6:.1f} MB')


if __name__ == '__main__':
    main()
