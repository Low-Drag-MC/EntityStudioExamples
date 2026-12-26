"""python -I tools/ai_playground/colossus/sound/fetch.py [name...] : gets the recordings the sounds of The Hill That Walks are made of.

Everything is CC0 or public domain (see SOURCES.md). It lands in tmp/showcase/colossus/sound/downloads/<name>/, which is never
committed. What other examples here have already fetched is used from where it lies. Run it again after a broken download: files
that are there are skipped. About 1 GB from nothing, most of it strings.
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
DOWNLOADS = os.path.join(SHOWCASE, 'colossus', 'sound', 'downloads')
OTHERS = os.path.join(SHOWCASE, 'gravity', 'downloads'), os.path.join(SHOWCASE, 'band', 'downloads')
AGENT = {'User-Agent': 'Mozilla/5.0 (compatible; sample-fetch/1.0)'}

# name: (repository, commit, what to take of it)
LIBRARIES = {
    'vcsl': ('sgossner/VCSL', 'c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e',
             r'^LICENSE$|^README.md$|/Dan Tranh/(Normal|Tremolo)/|/Baroque (Tenor|Bass) Recorder/Sustain/|/Wine Glasses/Sustains/'
             r'|/Hand Bells, Nepalese/|/Hand Chimes/|/Bell Tree/Individual/|/Mark Trees/Legacy/windchimes_slowAsc1'),
    'vsco': ('sgossner/VSCO-2-CE', '440300901dfe9275fd84e0b7763af1f8443ae62e',
             r'^LICENSE$|^README.md$|^Brass/(F Horn|Tenor Trombone|Tuba|Trumpet)/sus/|^Woodwinds/Flute/susNV/'
             r'|^Strings/(Violin Section/(susVib|Trem)|Viola Section/(susvib|spic|trem)|Cello Section/(susvib|spic|trem))/'
             r'|^Strings/Solo Contrabass/(SusVib|Spic)/|^VSCO 1 Percussion/drums/(bass/bdrum_[mpf]+_|other/ethnic/giant/)'
             r'|^VSCO 1 Percussion/varMetal/(Gong/gong_hit_ff\.wav|Cymbals/susp/susp_hit_softmall_(f|ff|roll2_cresc)\.wav)'
             r'|^Percussion/bassdrum_rub|^Miscellania Raw/Misc 1/brick_scrape2'),
}

# single recordings of Freesound out of the data set FSD50K, each given to the public domain by whoever made it
CLIPS = 'Fhrozen/FSD50k', 'ccf1acaff12f3f4a4c10052dddafbb6d22152c9b'
# recordings of the United States National Park Service, public domain
PARKS = 'https://www.nps.gov/'


def tables():
    """The clips of Freesound as (number, part of the data set) and those of the parks as (file, address): out of SOURCES.md."""
    with open(os.path.join(HERE, 'SOURCES.md'), encoding='utf-8') as file:
        text = file.read()
    return re.findall(r'^\| (\d+) \| (dev|eval) \|', text, re.M), \
        [(url.rsplit('/', 1)[1], PARKS + url) for url in re.findall(r'^\| `([^`]+\.mp3)` \|', text, re.M)]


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


def single(kind):
    """What is not there yet of the single recordings, as (address, path)."""
    clips, parks = tables()
    if kind == 'fsd':
        repository, commit = CLIPS
        every = [(f'https://huggingface.co/datasets/{repository}/resolve/{commit}/clips/{part}/{number}.wav', number + '.wav')
                 for number, part in clips]
    else:
        every = [(url, name) for name, url in parks]
    return [(url, os.path.join(DOWNLOADS, kind, name)) for url, name in every
            if not any(os.path.exists(os.path.join(d, kind, name)) for d in (DOWNLOADS, *OTHERS))]


def missing():
    """The names of what is not here, or not all of it."""
    return [name for name in LIBRARIES if lacking(name) is None or lacking(name)] + [k for k in ('fsd', 'nps') if single(k)]


def main():
    for name in sys.argv[1:] or [*LIBRARIES, 'fsd', 'nps']:
        take(name, single(name)) if name in ('fsd', 'nps') else library(name)


if __name__ == '__main__':
    main()
