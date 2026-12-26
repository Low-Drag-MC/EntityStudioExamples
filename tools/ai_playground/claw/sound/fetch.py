"""python -I tools/ai_playground/claw/sound/fetch.py [name...] : gets the recordings the sounds of Clutch are made of.

Everything is CC0 or public domain (see SOURCES.md). It lands in tmp/showcase/claw/sound/downloads/<name>/, which is never committed.
What other examples here have already fetched is used from where it lies. Run it again after a broken download: files that are there
are skipped. About 900 MB from nothing.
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
DOWNLOADS = os.path.join(SHOWCASE, 'claw', 'sound', 'downloads')
OTHERS = tuple(os.path.join(SHOWCASE, *path) for path in (('tabletop', 'sound', 'downloads'), ('colossus', 'sound', 'downloads'), ('gravity', 'downloads'),
                                                          ('band', 'downloads')))
AGENT = {'User-Agent': 'Mozilla/5.0 (compatible; sample-fetch/1.0)'}

# name: (repository, commit, what to take of it)
STRUCK = '^Idiophones/Struck Idiophones/'
LIBRARIES = {
    'vcsl': ('sgossner/VCSL', 'c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e',
             rf'^LICENSE$|^README.md$|^Electrophones/TX81Z/(FM Piano/|Origin)|{STRUCK}Vibraphone/Soft Mallets/|{STRUCK}Claps/|{STRUCK}Mark Trees/Legacy/'
             rf'|{STRUCK}Bell Tree/|{STRUCK}Suspended Cymbal 1/susCymb1_cresc|/Timpani 1/Hit/'),
    'bass': ('sfzinstruments/karoryfer.growlybass', '4f483268fc66b5a6d5781d421c0d11b8d08d3fc6', r'^(sustain|staccato)/|^LICENSE$|^readme.txt$'),
    'jazz': ('sfzinstruments/virtuosity_drums', '9f04cf9a734527edfbb0a4eee1f674e45bbf71bc',
             r'^LICENSE$|^README.md$|^Samples/(kickmic|snaremic|oh|room)/(kick/|hh/|crash/|ride/|htom/[a-z]+_htom_center|ltom/[a-z]+_ltom_center'
             r'|snare/[a-z]+_snare_(center|rimshot|crossstick|buzz|flam)_)|^Samples/perc/(close|oh)/(shaker|tambourine|cowbell)/'),
    'guitar': ('freepats/electric-guitar-FSBS-direct', '4c1d54601836c3e1a262b0bb0f3dea0c0a881ad3', r'^samples/bridge/.*_soft_|^LICENSE.txt$|^README.txt$'),
    'body': ('sfzinstruments/body_percussion', '4ac9d8966679c648b62fa10a188179e186b97f24', r'^LICENSE$|^readme.txt$|^Samples/'),
}

# single recordings of Freesound out of the data set FSD50K, each given to the public domain by whoever made it
CLIPS = 'Fhrozen/FSD50k', 'ccf1acaff12f3f4a4c10052dddafbb6d22152c9b'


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
        else:
            library(name)


if __name__ == '__main__':
    main()
