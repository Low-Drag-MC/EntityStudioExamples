"""python -I tools/ai_playground/tabletop/sound/fetch.py [name...] : gets the recordings the sounds of The Nursery Floor War are made of.

Everything is CC0 or public domain (see SOURCES.md). It lands in tmp/showcase/tabletop/sound/downloads/<name>/, which is never
committed. What other examples here have already fetched is used from where it lies. Run it again after a broken download: files
that are there are skipped. About 500 MB from nothing. `scores` are the sheets of music.py's notes; no sound needs them.
"""
import json
import os
import re
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
SHOWCASE = os.path.join(os.path.abspath(os.path.join(HERE, '..', '..', '..', '..')), 'tmp', 'showcase')
DOWNLOADS = os.path.join(SHOWCASE, 'tabletop', 'sound', 'downloads')
OTHERS = tuple(os.path.join(SHOWCASE, *path) for path in (('colossus', 'sound', 'downloads'), ('gravity', 'downloads'), ('band', 'downloads')))
AGENT = {'User-Agent': 'Mozilla/5.0 (compatible; sample-fetch/1.0)'}

# name: (repository, commit, what to take of it)
LIBRARIES = {
    'vcsl': ('sgossner/VCSL', 'c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e',
             r'^LICENSE$|^README.md$|/Struck Idiophones/Glockenspiel/|/Struck Idiophones/Xylophone/Hard Mallets/|/Train Whistle, Toy/'),
    'vsco': ('sgossner/VSCO-2-CE', '440300901dfe9275fd84e0b7763af1f8443ae62e',
             r'^LICENSE$|^README.md$|^Woodwinds/(Piccolo/Stac|Bassoon/(stac|vib)|Clarinet/stac|Flute/(stac|susNV)|Oboe/Stacc)/'
             r'|^Brass/(Trumpet/(stac|straightM-sus)|F Horn/(stac|sus)|Tenor Trombone/stac)/|^Strings/Violin Section/Spic/'
             r'|^Strings/Viola Section/(pizz|spic|susvib)/|^Strings/Cello Section/pizzT/|^Strings/Solo Contrabass/Pizz/'
             r'|^VSCO 1 Percussion/(drums/snare/drum3_marching|varMetal/triangle/2|varMetal/Cymbals/clash)/|^VSCO 1 Percussion/drums/bass/bdrum_[mpf]+_'),
}

# single recordings of Freesound out of the data set FSD50K, each given to the public domain by whoever made it
CLIPS = 'Fhrozen/FSD50k', 'ccf1acaff12f3f4a4c10052dddafbb6d22152c9b'
MUTOPIA = 'https://raw.githubusercontent.com/MutopiaProject/MutopiaProject/6cf8b654c687601ac4d1142184ace165f72d8cb8/ftp/TchaikovskyPI/O39/'
PAGES = 'https://archive.org/download/suiteforfullorch00tcha/page/n{}_w1600.jpg'
SCORES = [('https://vivace-music.org/library/march-the-nutcracker-tchaikovsky-piano/musicxml/march-the-nutcracker-tchaikovsky.mxl',
           'score-hinci/march-the-nutcracker-tchaikovsky.mxl'),
          (MUTOPIA + '16OldFrenchSong/16OldFrenchSong.ly', 'score-oldfrenchsong/16OldFrenchSong.ly'),
          *((PAGES.format(k), f'score-schirmer1918/p{k}.jpg') for k in range(21, 29))]


def table():
    """The clips of Freesound as (number, part of the data set), out of SOURCES.md."""
    with open(os.path.join(HERE, 'SOURCES.md'), encoding='utf-8') as file:
        return re.findall(r'^\| (\d+) \| (dev|eval) \|', file.read(), re.M)


def get(url, tries=4):
    for k in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=120) as r:
                return r.read()
        except OSError:
            if k == tries - 1:
                raise


def keep(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path + '.part', 'wb') as file:
        file.write(data)
    os.replace(path + '.part', path)


def take(name, jobs):
    print(f'{name}: {len(jobs)} files to get', flush=True)
    with ThreadPoolExecutor(16) as pool:
        for _ in pool.map(lambda job: keep(job[1], get(job[0])), jobs):
            pass


def lacking(name):
    """What is not there yet of a library, as (address, path); None if not even its list of files is."""
    repository, commit, wanted = LIBRARIES[name]
    listed = next((p for p in (os.path.join(d, name, '_tree.json') for d in (DOWNLOADS, *OTHERS)) if os.path.exists(p)), None)
    if not listed:
        return None
    with open(listed, encoding='utf-8') as file:
        tree = json.load(file)
    wanted = re.compile(wanted)
    jobs = []
    for entry in tree['tree']:
        path = entry['path']
        if entry['type'] != 'blob' or not wanted.search(path) or '..' in path.split('/') or ':' in path:
            continue
        places = [os.path.join(d, name, *path.split('/')) for d in (DOWNLOADS, *OTHERS)]
        if not any(os.path.exists(p) and os.path.getsize(p) == entry['size'] for p in places):
            jobs.append((f'https://raw.githubusercontent.com/{repository}/{commit}/{urllib.parse.quote(path)}', places[0]))
    return jobs


def library(name):
    if lacking(name) is None:
        repository, commit, _ = LIBRARIES[name]
        keep(os.path.join(DOWNLOADS, name, '_tree.json'), get(f'https://api.github.com/repos/{repository}/git/trees/{commit}?recursive=1'))
    take(name, lacking(name))


def single():
    """What is not there yet of the single recordings, as (address, path)."""
    repository, commit = CLIPS
    return [(f'https://huggingface.co/datasets/{repository}/resolve/{commit}/clips/{part}/{number}.wav', os.path.join(DOWNLOADS, 'fsd', number + '.wav'))
            for number, part in table() if not any(os.path.exists(os.path.join(d, 'fsd', number + '.wav')) for d in (DOWNLOADS, *OTHERS))]


def missing():
    """The names of what is not here, or not all of it."""
    return [name for name in LIBRARIES if lacking(name) is None or lacking(name)] + (['fsd'] if single() else [])


def main():
    for name in sys.argv[1:] or [*LIBRARIES, 'fsd']:
        if name == 'fsd':
            take(name, single())
        elif name == 'scores':
            take(name, [(url, p) for url, p in ((url, os.path.join(DOWNLOADS, *path.split('/'))) for url, path in SCORES) if not os.path.exists(p)])
        else:
            library(name)


if __name__ == '__main__':
    main()
