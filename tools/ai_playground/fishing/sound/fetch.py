"""python -I tools/ai_playground/fishing/sound/fetch.py [name...] : gets the recordings the sounds of The Sea in a Bottle are made of.

Everything is CC0 or public domain (see SOURCES.md). It lands in tmp/showcase/fishing/sound/downloads/<name>/, which is never committed.
What other examples here have already fetched is used from where it lies. Run it again after a broken download: files that are there
are skipped. About 760 MB from nothing.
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
DOWNLOADS = os.path.join(SHOWCASE, 'fishing', 'sound', 'downloads')
OTHERS = tuple(os.path.join(SHOWCASE, *path) for path in (('claw', 'sound', 'downloads'), ('tabletop', 'sound', 'downloads'), ('colossus', 'sound', 'downloads'),
                                                          ('gravity', 'downloads'), ('band', 'downloads')))
AGENT = {'User-Agent': 'Mozilla/5.0 (compatible; sample-fetch/1.0)'}

# name: (repository, commit, what to take of it)
STRUCK = '^Idiophones/Struck Idiophones/'
LIBRARIES = {
    'vcsl': ('sgossner/VCSL', 'c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e',
             rf'^LICENSE$|^README.md$|/Folk Harp/|/Wine Glasses/Sustains/|{STRUCK}Glockenspiel/|/Struck Membranophones/Frame Drum/'),
    'vsco': ('sgossner/VSCO-2-CE', '440300901dfe9275fd84e0b7763af1f8443ae62e',
             r'^LICENSE$|^README.md$|^Brass/F Horn/sus/|^Strings/Violin Section/(susVib|Trem)/|^Strings/Viola Section/(susvib|spic)/'
             r'|^Strings/Cello Section/(susvib|spic|trem)/|^Strings/Solo Contrabass/(SusVib|Spic)/'),
    'accordion': ('freepats/button-accordion-HN', 'd70d16456fd99305d1c24c612b205ab38846eb0f', r'\.flac$|^LICENSE|^README'),
    'spanish': ('freepats/spanish-classical-guitar', '6f4eb1b092acc88f5448cea1a0001bd07b971af8', r'^samples/|^LICENSE$|^README.md$'),
    'doublebass': ('sfzinstruments/dsmolken.double-bass', 'c2985eb647109d2a8f30a70071e3e163339d7396', r'^LICENSE$|^readme.txt$|^pizz/[^/]*\.wav$'),
}

# single recordings of Freesound out of the data set FSD50K, each given to the public domain by whoever made it
CLIPS = 'Fhrozen/FSD50k', 'ccf1acaff12f3f4a4c10052dddafbb6d22152c9b'
PARKS = 'https://www.nps.gov/'


def table():
    """The clips of Freesound as (number, part of the data set), out of SOURCES.md."""
    with open(os.path.join(HERE, 'SOURCES.md'), encoding='utf-8') as file:
        return re.findall(r'^\| (\d+) \| (dev|eval) \|', file.read(), re.M)


def recorded():
    """The recordings of the National Park Service, as paths below its address, out of SOURCES.md."""
    with open(os.path.join(HERE, 'SOURCES.md'), encoding='utf-8') as file:
        return re.findall(r'^\| `([^`]+\.mp3)` \|', file.read(), re.M)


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
    with ThreadPoolExecutor(8) as pool:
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


def single(kind):
    """What is not there yet of the single recordings, as (address, path)."""
    if kind == 'nps':
        rows = [(PARKS + path, path.split('/')[-1]) for path in recorded()]
    else:
        repository, commit = CLIPS
        rows = [(f'https://huggingface.co/datasets/{repository}/resolve/{commit}/clips/{part}/{number}.wav', number + '.wav') for number, part in table()]
    return [(url, os.path.join(DOWNLOADS, kind, file)) for url, file in rows
            if not any(os.path.exists(os.path.join(d, kind, file)) for d in (DOWNLOADS, *OTHERS))]


def missing():
    """The names of what is not here, or not all of it."""
    return [name for name in LIBRARIES if lacking(name) is None or lacking(name)] + [kind for kind in ('fsd', 'nps') if single(kind)]


def main():
    for name in sys.argv[1:] or [*LIBRARIES, 'fsd', 'nps']:
        if name in ('fsd', 'nps'):
            take(name, single(name))
        else:
            library(name)


if __name__ == '__main__':
    main()
